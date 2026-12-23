#!/usr/bin/env bash
# Creates the Jira ticket from a draft, labels it, links it to the workflow run and moves it to In
# Progress (OCD-5609).
#
# The OCD create screen has no Labels field, so the labels in the draft are not sent with the
# create; they are added to the new ticket afterwards, through the edit call.
#
# This repository is public, so in CI the output is world-readable: it prints the ticket key and
# status messages only, never the ticket content, a credential, or a response from Jira.
#
# Usage:   create_ticket.sh --draft ticket-draft.json --run-url URL --out ticket-key.txt [--dry-run]
#   --draft    the create-issue payload written by draft_ticket.sh
#   --run-url  link to the workflow run, added to the ticket as a remote link
#   --out      receives the new ticket key (written as soon as the ticket exists)
#   --dry-run  call nothing and create nothing; only say what would have happened
#
# Environment: JIRA_BASE_URL, JIRA_API_TOKEN, optional JIRA_USER (see lib_autofix.sh).
#
# Exit status: 0 done, 1 Jira refused or failed (when the ticket was created but the labels or the
# link failed, the key is still in --out and on stdout), 2 bad usage or setup.
set -u
set -o pipefail

HERE=$(cd "$(dirname "$0")" && pwd)
# shellcheck source=lib_autofix.sh
. "$HERE/lib_autofix.sh"

usage() {
  echo "usage: create_ticket.sh --draft FILE --run-url URL --out FILE [--dry-run]" >&2
  exit 2
}

DRAFT=
RUN_URL=
OUT=
DRY_RUN=0
while [ $# -gt 0 ]; do
  case $1 in
    --draft) DRAFT=${2:-}; shift 2 ;;
    --run-url) RUN_URL=${2:-}; shift 2 ;;
    --out) OUT=${2:-}; shift 2 ;;
    --dry-run) DRY_RUN=1; shift ;;
    *) usage ;;
  esac
done
[ -n "$DRAFT" ] && [ -n "$RUN_URL" ] && [ -n "$OUT" ] || usage
[ -f "$DRAFT" ] || { echo "draft not found" >&2; exit 2; }
command -v jq >/dev/null 2>&1 || { echo "missing required tool: jq" >&2; exit 2; }

if [ "$DRY_RUN" = 1 ]; then
  echo "dry run: would create 1 ticket and link it to the run"
  exit 0
fi

jira_init || exit 2
trap jira_cleanup EXIT

# Jira's 400 names the fields it refused under "errors". Only those names are printed, and only
# when they look like field ids; the messages can quote the ticket content, so they never are.
say_refused_fields() {
  local rejected
  rejected=$(jq_text -r '(.errors // {}) | keys | map(select(test("^[A-Za-z0-9_]{1,64}$"))) | join(",")' \
               "$(native_path "$JIRA_BODY_FILE")" 2>/dev/null) || rejected=
  [ -z "$rejected" ] || echo "fields refused by Jira: $rejected" >&2
}

jq 'del(.fields.labels)' "$(native_path "$DRAFT")" | tr -d '\r' > "$JIRA_TMP/create.json" || exit 2
jq '{update: {labels: ((.fields.labels // []) | map({add: .}))}}' "$(native_path "$DRAFT")" \
  | tr -d '\r' > "$JIRA_TMP/labels.json" || exit 2

rm -f "$OUT"
jira_request POST /rest/api/2/issue "$JIRA_TMP/create.json"
if [ "$JIRA_STATUS" != 201 ]; then
  echo "ticket creation failed: HTTP $JIRA_STATUS" >&2
  say_refused_fields
  exit 1
fi
key=$(jq_text -r '.key // empty' "$(native_path "$JIRA_BODY_FILE")")
if ! [[ $key =~ ^OCD-[0-9]+$ ]]; then
  echo "ticket creation failed: unexpected response" >&2
  exit 1
fi
printf '%s\n' "$key" > "$OUT"
echo "ticket=$key"

# Both of the next two calls are tried even if the first fails; a ticket without its labels or
# its link is reported as a failure, with the key kept.
status=0
jira_request PUT "/rest/api/2/issue/$key" "$JIRA_TMP/labels.json"
if [ "$JIRA_STATUS" = 204 ]; then
  echo "labelled"
else
  echo "labelling failed: HTTP $JIRA_STATUS"
  say_refused_fields
  status=1
fi

jq -n --arg url "$RUN_URL" --arg title 'Nightly security scan run' '{object: {url: $url, title: $title}}' \
  | tr -d '\r' > "$JIRA_TMP/link.json"
jira_request POST "/rest/api/2/issue/$key/remotelink" "$JIRA_TMP/link.json"
case $JIRA_STATUS in
  200|201) echo "linked to the run" ;;
  *) echo "link failed: HTTP $JIRA_STATUS"; status=1 ;;
esac
# The ticket is picked up as soon as it exists. A ticket left where it was is only untidy, so this
# never fails the script.
if jira_start_work "$key"; then
  echo "moved to In Progress"
else
  echo "could not move the ticket to In Progress"
fi

exit $status
