#!/usr/bin/env bash
# One nightly run of the automated dependency fixes (OCD-5609).
#
# Picks the fixable Maven findings from the repository scan, checks them against staging, creates
# one Jira ticket, makes the OCD-nnnn branch off staging, builds and tests, opens one PR to staging
# and, when the build passed, merges the branch into development.
#
# This repository is public, so in CI the output is world-readable: it prints step names, counts and
# the ticket key, never a CVE, a package, a response, a log or a credential. Everything that names
# findings is written to files in --out-dir, which must stay on the runner.
#
# Usage:
#   cve_autofix.sh --report repo.json --scan-root DIR --staging-root DIR --out-dir DIR --run-url URL
#                  [--cards-dir DIR] [--dry-run] [--no-build]
#
#   --report        the Trivy JSON of the repository scan (run_scans.sh writes repo.json)
#   --scan-root     the checkout that was scanned (the default branch, staging)
#   --staging-root  a clean git checkout of staging, with full history and push access; the branch is
#                   made here and development is merged here
#   --out-dir       receives selection.json, ticket-draft.json/.md, changes/ (diff, texts, build log),
#                   result.json and the logs of the git and gh commands
#   --run-url       link to the workflow run, put on the ticket and in failure comments
#   --dry-run       select, check staging and draft the ticket, then stop: nothing is created or pushed.
#                   Without Jira settings it still runs, but skips the look at existing tickets and
#                   says so (result.json: tickets_checked false); a live run always needs Jira
#   --no-build      skip the build and tests (for trying the flow locally)
#   --cards-dir     also write the Teams card, card-90.json, here (the folder of the scan cards, so
#                   post_cards.sh posts it last); built for every outcome, including failures
#
# Environment: JIRA_BASE_URL, JIRA_API_TOKEN, optional JIRA_USER (lib_autofix.sh); gh must be logged in
# (GH_TOKEN). Optional: GH_REPO (default chpladmin/chpl-api), GIT_REMOTE (origin), STAGING_BRANCH
# (staging), DEV_BRANCH (development), BOT_NAME and BOT_EMAIL (the git identity of the commits).
#
# result.json: outcome (completed | nothing_to_do | dry_run | failed), ticket, pull_request,
# failed_step, run_url, applied, and every list of findings that were skipped, with the reason.
#
# A failure BEFORE the ticket exists fails the run (exit 1). A failure AFTER it labels the ticket
# cve-automation-failed, comments with the failing step and the run link, skips the push to
# development, and ends the run with exit 0: the ticket and the Teams digest carry the signal.
#
# Exit status: 0 done, 1 failed before the ticket existed, 2 bad usage or setup.
set -u
set -o pipefail

HERE=$(cd "$(dirname "$0")" && pwd)
# shellcheck source=lib_autofix.sh
. "$HERE/lib_autofix.sh"

usage() {
  echo "usage: cve_autofix.sh --report FILE --scan-root DIR --staging-root DIR --out-dir DIR --run-url URL [--cards-dir DIR] [--dry-run] [--no-build]" >&2
  exit 2
}

REPORT=
SCAN_ROOT=
STAGING=
OUT=
RUN_URL=
DRY_RUN=0
CARDS_DIR=
BUILD=1
while [ $# -gt 0 ]; do
  case $1 in
    --report) REPORT=${2:-}; shift 2 ;;
    --scan-root) SCAN_ROOT=${2:-}; shift 2 ;;
    --staging-root) STAGING=${2:-}; shift 2 ;;
    --out-dir) OUT=${2:-}; shift 2 ;;
    --run-url) RUN_URL=${2:-}; shift 2 ;;
    --dry-run) DRY_RUN=1; shift ;;
    --no-build) BUILD=0; shift ;;
    --cards-dir) CARDS_DIR=${2:-}; shift 2 ;;
    *) usage ;;
  esac
done
[ -n "$REPORT" ] && [ -n "$SCAN_ROOT" ] && [ -n "$STAGING" ] && [ -n "$OUT" ] && [ -n "$RUN_URL" ] || usage
[ -f "$REPORT" ] || { echo "report not found" >&2; exit 2; }
[ -d "$SCAN_ROOT" ] || { echo "scan root not found" >&2; exit 2; }
[ -d "$STAGING" ] || { echo "staging root not found" >&2; exit 2; }
for tool in jq git gh curl; do
  command -v "$tool" >/dev/null 2>&1 || { echo "missing required tool: $tool" >&2; exit 2; }
done

STAGING=${STAGING%/}
SCAN_ROOT=${SCAN_ROOT%/}
# The workflow checks staging out a second time inside the checkout that was scanned. Those poms are
# the same files again, and must not be counted twice, so the selector is told to skip that directory.
skip_args=()
case "$STAGING/" in
  "$SCAN_ROOT"/*) skip_args=(--skip-dir "${STAGING#"$SCAN_ROOT"/}") ;;
esac
REMOTE=${GIT_REMOTE:-origin}
STAGING_BRANCH=${STAGING_BRANCH:-staging}
DEV_BRANCH=${DEV_BRANCH:-development}
REPO=${GH_REPO:-chpladmin/chpl-api}
BOT_NAME=${BOT_NAME:-chpl-bot}
BOT_EMAIL=${BOT_EMAIL:-chpl-bot@users.noreply.github.com}

# The branch is made from whatever is checked out, so make sure that is staging.
current_branch=$(git -C "$STAGING" rev-parse --abbrev-ref HEAD 2>/dev/null) || { echo "staging root is not a git checkout" >&2; exit 2; }
[ "$current_branch" = "$STAGING_BRANCH" ] || { echo "staging root is not on $STAGING_BRANCH" >&2; exit 2; }
[ -z "$(git -C "$STAGING" status --porcelain)" ] || { echo "staging root has uncommitted changes" >&2; exit 2; }

mkdir -p "$OUT" || exit 2
OUT=$(cd "$OUT" && pwd)
rm -rf "$OUT/changes" "$OUT"/result.json "$OUT"/selection*.json "$OUT"/blocked.txt "$OUT"/ticket-* \
       "$OUT"/git.log "$OUT"/gh.log
[ -z "$CARDS_DIR" ] || rm -f "$CARDS_DIR/card-90.json"

# --- state, and how a run ends ----------------------------------------------------------------
STEP=
outcome=
ticket=
pr_url=
failed_step=
branch_created=0
result_written=0
# 0 only for a dry run without Jira settings: the existing tickets were then not looked at.
tickets_checked=1

# The identity is set through the environment as well as -c: GIT_AUTHOR_* and GIT_COMMITTER_* in the
# caller's environment would otherwise win over -c user.name and misattribute the commits.
git_bot() {
  GIT_AUTHOR_NAME=$BOT_NAME GIT_AUTHOR_EMAIL=$BOT_EMAIL GIT_COMMITTER_NAME=$BOT_NAME GIT_COMMITTER_EMAIL=$BOT_EMAIL \
    git -C "$STAGING" -c "user.name=$BOT_NAME" -c "user.email=$BOT_EMAIL" "$@"
}

# The poms were edited in place before the ticket existed; put staging back if no branch took them.
revert_edits() {
  [ "$branch_created" = 1 ] || git -C "$STAGING" checkout -q -- . >/dev/null 2>&1
}

# result.json: everything the Teams digest needs, including the findings that were skipped.
write_result() {
  local selection='{}' changes='{}'
  if [ -f "$OUT/selection.json" ]; then selection=$(cat "$OUT/selection.json")
  elif [ -f "$OUT/selection-initial.json" ]; then selection=$(cat "$OUT/selection-initial.json"); fi
  [ -f "$OUT/changes/changes.json" ] && changes=$(cat "$OUT/changes/changes.json")
  jq -n --argjson selection "$selection" --argjson changes "$changes" --arg outcome "$outcome" \
        --arg ticket "$ticket" --arg pr "$pr_url" --arg step "$failed_step" --arg run "$RUN_URL" \
        --argjson checked "$([ "$tickets_checked" = 1 ] && echo true || echo false)" '
    def orNull: if . == "" then null else . end;
    {outcome: $outcome, ticket: ($ticket | orNull), pull_request: ($pr | orNull), failed_step: ($step | orNull),
     run_url: $run,
     applied: (($changes.applied // []) | map({package, installed, target})),
     skipped_major: ($selection.skipped_major // []),
     skipped_transitive: ($selection.skipped_transitive // []),
     skipped_other: ($selection.skipped_other // []),
     skipped_ticketed: ($selection.skipped_ticketed // []),
     skipped_not_on_staging: ($changes.skipped_not_on_staging // []),
     skipped_unbumpable: ($changes.skipped_unbumpable // []),
     tickets_checked: $checked,
     no_fix: ($selection.counts.no_fix // 0)}' | tr -d '\r' > "$OUT/result.json"
  result_written=1
  [ -z "$CARDS_DIR" ] || "$HERE/autofix_card.sh" --result "$OUT/result.json" --out "$CARDS_DIR/card-90.json" \
    --title "Automated dependency fixes: ${REPO##*/}" || echo "could not build the Teams card"
}

on_exit() {
  local code=$?
  if [ "$result_written" != 1 ]; then
    outcome=failed
    failed_step=${failed_step:-${STEP:-unexpected error}}
    write_result
  fi
  jira_cleanup
  exit "$code"
}
trap on_exit EXIT

step() { STEP=$1; echo "step: $1"; }

# A failure before the ticket exists fails the run.
fail_before_ticket() {
  outcome=failed
  failed_step=$1
  echo "failed: $1"
  revert_edits
  write_result
  exit 1
}

# A failure after the ticket exists: label it, say where it stopped, and end the run normally.
fail_after_ticket() {
  outcome=failed
  failed_step=$1
  echo "failed: $1"
  case $1 in
    "create branch"|commit|"push branch"|"merge to development"|"push to development") show_git_output "$OUT/git.log" ;;
  esac
  local text="The automated dependency update stopped at this step: $1."$'\n'"Run: $RUN_URL"
  [ -z "$pr_url" ] || text+=$'\n'"Pull request: $pr_url"
  jira_add_label "$ticket" cve-automation-failed || echo "could not label the ticket (HTTP $JIRA_STATUS)"
  jira_add_comment "$ticket" "$text" || echo "could not comment on the ticket (HTTP $JIRA_STATUS)"
  revert_edits
  write_result
  exit 0
}

finish() {
  outcome=$1
  echo "outcome=$outcome ticket=${ticket:-none}"
  write_result
  exit 0
}

# --- 1. what is fixable, and what is already being handled ------------------------------------
# A dry run creates nothing, so it can run before Jira is connected: it then skips the look at the
# existing tickets and says so in result.json and on the card. A live run needs Jira.
if [ "$DRY_RUN" = 1 ] && { [ -z "${JIRA_BASE_URL:-}" ] || [ -z "${JIRA_API_TOKEN:-}" ]; }; then
  tickets_checked=0
else
  jira_init || fail_before_ticket "jira settings"
fi

step "select fixes"
"$HERE/select_fixes.sh" --report "$REPORT" --repo-root "$SCAN_ROOT" --out "$OUT/selection-initial.json" \
  "${skip_args[@]}" || fail_before_ticket "select fixes"

if [ "$tickets_checked" = 1 ]; then
  step "check existing tickets"
  "$HERE/find_blocked.sh" --selection "$OUT/selection-initial.json" --out "$OUT/blocked.txt" \
    || fail_before_ticket "check existing tickets"
else
  step "check existing tickets (skipped: no Jira settings)"
  : > "$OUT/blocked.txt"
fi
"$HERE/select_fixes.sh" --report "$REPORT" --repo-root "$SCAN_ROOT" --out "$OUT/selection.json" \
  --blocked-labels "$OUT/blocked.txt" "${skip_args[@]}" || fail_before_ticket "select fixes"
[ "$(jq_text '.eligible | length' "$(native_path "$OUT/selection.json")")" -gt 0 ] || finish nothing_to_do

# --- 2. what staging actually needs: edit the poms before any ticket exists -------------------
step "apply version changes"
"$HERE/prepare_changes.sh" --selection "$OUT/selection.json" --repo-root "$STAGING" --out-dir "$OUT/changes" \
  --no-build || fail_before_ticket "apply version changes"
[ "$(jq_text '.applied | length' "$(native_path "$OUT/changes/changes.json")")" -gt 0 ] || finish nothing_to_do

# --- 3. the ticket describes exactly the bumps that were applied ------------------------------
step "draft ticket"
jq_text --slurpfile changes "$(native_path "$OUT/changes/changes.json")" \
  '.eligible |= map(select(.package as $package | $changes[0].applied | map(.package) | index($package)))' \
  "$(native_path "$OUT/selection.json")" > "$OUT/selection-applied.json" || fail_before_ticket "draft ticket"
"$HERE/draft_ticket.sh" --selection "$OUT/selection-applied.json" --run-url "$RUN_URL" --out-dir "$OUT" \
  || fail_before_ticket "draft ticket"
[ "$DRY_RUN" = 0 ] || { revert_edits; finish dry_run; }

step "create ticket"
if ! "$HERE/create_ticket.sh" --draft "$OUT/ticket-draft.json" --run-url "$RUN_URL" --out "$OUT/ticket-key.txt"; then
  # The key file exists when the ticket was created but could not be labelled or linked to the run.
  [ -s "$OUT/ticket-key.txt" ] || fail_before_ticket "create ticket"
  ticket=$(tr -d '\r\n' < "$OUT/ticket-key.txt")
  fail_after_ticket "label and link ticket"
fi
ticket=$(tr -d '\r\n' < "$OUT/ticket-key.txt")

# --- 4. from here on a failure marks the ticket ------------------------------------------------
step "create branch"
git_bot checkout -q -b "$ticket" >> "$OUT/git.log" 2>&1 || fail_after_ticket "create branch"
branch_created=1
# The texts are written before the ticket exists, with OCD-nnnn as a placeholder; this puts the real key in the
# commit message, the PR title and the PR body so the PR links back to Jira.
sed -i "s/OCD-nnnn/$ticket/g" "$OUT/changes/commit-message.txt" "$OUT/changes/pr-title.txt" "$OUT/changes/pr-body.md"

step "commit"
{ git_bot add -u && git_bot commit -q -F "$OUT/changes/commit-message.txt"; } >> "$OUT/git.log" 2>&1 \
  || fail_after_ticket "commit"

# The PR is opened even when the build failed, so a developer has something to fix.
build_ok=1
if [ "$BUILD" = 1 ]; then
  step "build and tests"
  (cd "$STAGING" && mvn -B test --file chpl/pom.xml > "$OUT/changes/build.log" 2>&1) || build_ok=0
fi

step "push branch"
git_bot push -q "$REMOTE" "$ticket" >> "$OUT/git.log" 2>&1 || fail_after_ticket "push branch"

step "open pull request"
pr_url=$(gh pr create -R "$REPO" --base "$STAGING_BRANCH" --head "$ticket" \
           --title "$(cat "$OUT/changes/pr-title.txt")" --body-file "$OUT/changes/pr-body.md" 2>> "$OUT/gh.log") \
  || { pr_url=; fail_after_ticket "open pull request"; }
pr_url=$(tail -n 1 <<< "$pr_url" | tr -d '\r')
[[ $pr_url =~ ^https://[^[:space:]]+$ ]] || { pr_url=; fail_after_ticket "open pull request"; }

[ "$build_ok" = 1 ] || fail_after_ticket "build and tests"

step "merge to development"
# The build and tests can leave tracked files modified after the commit (chpl-website's yarn.lock was
# one), and git will not switch branches over them. The branch is committed and pushed, so those
# changes are dropped. Only the file names and line counts are printed, never the changes.
if [ -n "$(git_bot status --porcelain --untracked-files=no 2>> "$OUT/git.log")" ]; then
  echo "dropping changes the build left in tracked files:"
  git_bot diff --stat 2>> "$OUT/git.log" | tr -d '\r' | cut -c1-120 | sed 's/^/  /'
  git_bot checkout -q -- . >> "$OUT/git.log" 2>&1 || fail_after_ticket "merge to development"
fi
{ git_bot fetch -q "$REMOTE" "$DEV_BRANCH" && git_bot checkout -q -B "$DEV_BRANCH" "$REMOTE/$DEV_BRANCH"; } \
  >> "$OUT/git.log" 2>&1 || fail_after_ticket "merge to development"
if ! git_bot merge -q --no-edit "$ticket" >> "$OUT/git.log" 2>&1; then
  git_bot merge --abort >> "$OUT/git.log" 2>&1
  fail_after_ticket "merge to development"
fi

step "push to development"
git_bot push -q "$REMOTE" "$DEV_BRANCH" >> "$OUT/git.log" 2>&1 || fail_after_ticket "push to development"

finish completed
