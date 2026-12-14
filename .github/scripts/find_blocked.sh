#!/usr/bin/env bash
# Finds which bumps in a selection already have a ticket or a PR, so a rerun never creates a
# duplicate (OCD-5609).
#
# Every bump has a label (select_fixes.sh: cve-auto-<group>_<artifact>-<target version>) that is
# put on its Jira ticket. A bump is blocked when a ticket with its label
#   - is not Done, or
#   - carries cve-automation-failed (it stays blocked until a developer clears the label), or
#   - is Done but its PR (found through the ticket key, which is the branch name) is open or was
#     closed without merging.
# A Done ticket whose PR was merged does not block: the fix is already in staging. A Done ticket
# with no PR at all does not block either.
#
# This repository is public, so in CI the output is world-readable: it prints counts only, and
# on a failure only the HTTP status, never the response.
#
# Usage:   find_blocked.sh --selection selection.json --out blocked.txt
#   --selection  the JSON written by select_fixes.sh
#   --out        receives the blocked labels, one per line (feed it to select_fixes.sh --blocked-labels)
#
# Environment: JIRA_BASE_URL, JIRA_API_TOKEN, optional JIRA_USER (see lib_autofix.sh);
#              GH_REPO or GITHUB_REPOSITORY (default chpladmin/chpl-api) and a working gh login.
#
# Exit status: 0 done, 1 Jira or GitHub could not be asked, 2 bad usage or setup.
set -u
set -o pipefail

HERE=$(cd "$(dirname "$0")" && pwd)
# shellcheck source=lib_autofix.sh
. "$HERE/lib_autofix.sh"

usage() {
  echo "usage: find_blocked.sh --selection FILE --out FILE" >&2
  exit 2
}

SELECTION=
OUT=
while [ $# -gt 0 ]; do
  case $1 in
    --selection) SELECTION=${2:-}; shift 2 ;;
    --out) OUT=${2:-}; shift 2 ;;
    *) usage ;;
  esac
done
[ -n "$SELECTION" ] && [ -n "$OUT" ] || usage
[ -f "$SELECTION" ] || { echo "selection not found" >&2; exit 2; }

jira_init || exit 2
trap jira_cleanup EXIT

repo=${GH_REPO:-${GITHUB_REPOSITORY:-chpladmin/chpl-api}}

mapfile -t labels < <(jq_text -r '.eligible[].label' "$(native_path "$SELECTION")")
: > "$OUT"
if [ "${#labels[@]}" -eq 0 ]; then
  echo "blocked=0 checked=0"
  exit 0
fi

# Labels are built by select_fixes.sh from [A-Za-z0-9._-], so they are safe inside JQL quotes.
quoted=
for label in "${labels[@]}"; do
  [[ $label =~ ^[A-Za-z0-9._-]+$ ]] || { echo "unexpected label format" >&2; exit 2; }
  quoted+="${quoted:+,}\"$label\""
done

# No status filter: a Done ticket still matters when its PR was closed without merging.
jira_search "project = OCD AND labels in ($quoted)" "status,labels"
if [ "$JIRA_STATUS" != 200 ]; then
  echo "jira search failed: HTTP $JIRA_STATUS" >&2
  exit 1
fi

# One line per (bump label, ticket): label, key, and whether the ticket blocks without a PR check.
jq_text -r --argjson wanted "$(printf '%s\n' "${labels[@]}" | jq -R . | jq -s .)" '
  .issues[] | . as $issue
  | ($issue.fields.labels // []) as $ticketLabels
  | ($issue.fields.status.statusCategory.key != "done" or ($ticketLabels | index("cve-automation-failed") != null)) as $blocks
  | $ticketLabels[] | select(. as $l | $wanted | index($l) != null)
  | [., $issue.key, ($blocks | tostring)] | @tsv' "$(native_path "$JIRA_BODY_FILE")" > "$JIRA_TMP/tickets.tsv" || exit 1

declare -A blocked=()
# First the tickets that block by themselves, then the PR check for finished ones.
while IFS=$'\t' read -r label key blocks; do
  [ "$blocks" = true ] && blocked[$label]=1
done < "$JIRA_TMP/tickets.tsv"
while IFS=$'\t' read -r label key blocks; do
  [ "$blocks" = true ] && continue
  [ -n "${blocked[$label]:-}" ] && continue
  states=$(gh pr list -R "$repo" --head "$key" --state all --json state 2>/dev/null | jq_text -r '.[].state') || {
    echo "could not look up pull requests" >&2
    exit 1
  }
  # CLOSED is a PR closed without merging (a merged one is MERGED).
  if grep -qE '^(OPEN|CLOSED)$' <<< "$states"; then
    blocked[$label]=1
  fi
done < "$JIRA_TMP/tickets.tsv"

printf '%s\n' "${!blocked[@]}" | sed '/^$/d' | sort > "$OUT"
echo "blocked=${#blocked[@]} checked=${#labels[@]}"
