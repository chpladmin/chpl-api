#!/usr/bin/env bash
# Shared helpers for the automated dependency-fix scripts (OCD-5609). Source this file; do not run it.
#
# This repository is public and so is the workflow log. Nothing here prints a request, a response
# or a credential: callers get an HTTP status and the response body in a file, and decide what to say.
#
# Jira settings (environment):
#   JIRA_BASE_URL   e.g. https://oncprojectracking.healthit.gov/support (no trailing slash)
#   JIRA_API_TOKEN  the service account's token
#   JIRA_USER       optional: when set the token is sent with Basic auth as USER:TOKEN, otherwise
#                   it is sent as a Bearer (personal access) token
#   JIRA_RETRIES    how many times a failed GET is retried (default 2). POSTs are never retried:
#                   retrying a create could make a duplicate ticket.

# Native Windows programs (curl, jq) need Windows paths when this runs under Git Bash.
native_path() { if command -v cygpath >/dev/null 2>&1; then cygpath -w "$1"; else printf '%s' "$1"; fi; }

# jq on Windows ends lines with CRLF; strip the CR wherever its output is used by the shell.
jq_text() { jq "$@" | tr -d '\r'; }

JIRA_TMP=

# jira_init: checks the settings (returns 2 when one is missing) and prepares a private directory
# holding the auth header, so the token never appears on a command line. Call jira_cleanup on exit.
jira_init() {
  if [ -z "${JIRA_BASE_URL:-}" ] || [ -z "${JIRA_API_TOKEN:-}" ]; then
    echo "JIRA_BASE_URL and JIRA_API_TOKEN must be set" >&2
    return 2
  fi
  command -v curl >/dev/null 2>&1 || { echo "missing required tool: curl" >&2; return 2; }
  command -v jq >/dev/null 2>&1 || { echo "missing required tool: jq" >&2; return 2; }
  JIRA_TMP=$(mktemp -d) || return 2
  chmod 700 "$JIRA_TMP"
  if [ -n "${JIRA_USER:-}" ]; then
    printf 'Authorization: Basic %s\n' "$(printf '%s:%s' "$JIRA_USER" "$JIRA_API_TOKEN" | base64 | tr -d '\r\n')" \
      > "$JIRA_TMP/auth"
  else
    printf 'Authorization: Bearer %s\n' "$JIRA_API_TOKEN" > "$JIRA_TMP/auth"
  fi
  JIRA_BODY_FILE="$JIRA_TMP/body.json"
}

jira_cleanup() { [ -z "$JIRA_TMP" ] || rm -rf "$JIRA_TMP"; }

# jira_request METHOD PATH [DATA_FILE]
# Sets JIRA_STATUS to the HTTP status (000 when curl itself failed) and leaves the response body
# in $JIRA_BODY_FILE. Prints nothing.
jira_request() {
  local method=$1 path=$2 data=${3:-} retries=0
  local args=(--silent --show-error --output "$(native_path "$JIRA_BODY_FILE")" --write-out '%{http_code}'
              --max-time 30 --request "$method"
              --header "@$(native_path "$JIRA_TMP/auth")" --header 'Accept: application/json')
  [ -n "$data" ] && args+=(--header 'Content-Type: application/json' --data-binary "@$(native_path "$data")")
  [ "$method" = GET ] && retries=${JIRA_RETRIES:-2}
  [ "$retries" -gt 0 ] && args+=(--retry "$retries" --retry-delay 2)
  : > "$JIRA_BODY_FILE"
  JIRA_STATUS=$(curl "${args[@]}" "$JIRA_BASE_URL$path" 2>/dev/null) || JIRA_STATUS=000
  JIRA_STATUS=${JIRA_STATUS:-000}
}

# jira_search JQL FIELDS   (GET /rest/api/2/search with the JQL URL-encoded)
jira_search() {
  local jql=$1 fields=$2 retries=${JIRA_RETRIES:-2}
  local args=(--silent --show-error --output "$(native_path "$JIRA_BODY_FILE")" --write-out '%{http_code}'
              --max-time 30 --get --header "@$(native_path "$JIRA_TMP/auth")" --header 'Accept: application/json'
              --data-urlencode "jql=$jql" --data-urlencode "fields=$fields" --data-urlencode 'maxResults=100')
  [ "$retries" -gt 0 ] && args+=(--retry "$retries" --retry-delay 2)
  : > "$JIRA_BODY_FILE"
  JIRA_STATUS=$(curl "${args[@]}" "$JIRA_BASE_URL/rest/api/2/search" 2>/dev/null) || JIRA_STATUS=000
  JIRA_STATUS=${JIRA_STATUS:-000}
}

# jira_add_label KEY LABEL: returns 0 when Jira accepted the label (it answers 204).
jira_add_label() {
  jq -n --arg label "$2" '{update: {labels: [{add: $label}]}}' | tr -d '\r' > "$JIRA_TMP/label.json"
  jira_request PUT "/rest/api/2/issue/$1" "$JIRA_TMP/label.json"
  [ "$JIRA_STATUS" = 204 ]
}

# show_git_output FILE: prints the last lines git wrote to FILE, for a failed git step. The workflow
# log is public, so credentials in URLs and anything that looks like a CVE id are masked; git's own
# messages name branches, files and refs, never findings.
show_git_output() {
  [ -s "$1" ] || return 0
  echo "git said (last lines):"
  tail -n 15 "$1" | tr -d '\r' \
    | sed -E 's|(https?://)[^/@[:space:]]*@|\1***@|g; s/CVE-[0-9]+-[0-9]+/CVE-***/g' \
    | cut -c1-200 | sed 's/^/  /'
}

# jira_transition_id KEY NAME: prints the id of the transition called NAME (any case) that the
# ticket offers right now; fails when there is none. Ids belong to the workflow, so they are looked up.
jira_transition_id() {
  local id
  jira_request GET "/rest/api/2/issue/$1/transitions"
  [ "$JIRA_STATUS" = 200 ] || return 1
  id=$(jq_text -r --arg name "$2" \
         '[.transitions[]? | select((.name | ascii_downcase) == ($name | ascii_downcase)) | .id][0] // empty' \
         "$(native_path "$JIRA_BODY_FILE")") || return 1
  [ -n "$id" ] || return 1
  printf '%s' "$id"
}

# jira_transition KEY NAME: returns 0 when Jira accepted the transition (it answers 204).
jira_transition() {
  local id
  id=$(jira_transition_id "$1" "$2") || return 1
  jq -n --arg id "$id" '{transition: {id: $id}}' | tr -d '\r' > "$JIRA_TMP/transition.json"
  jira_request POST "/rest/api/2/issue/$1/transitions" "$JIRA_TMP/transition.json"
  [ "$JIRA_STATUS" = 204 ]
}

# jira_start_work KEY: moves the ticket to In Progress. When the ticket does not offer In Progress
# from its current status, it goes to To Do first.
jira_start_work() {
  jira_transition "$1" "In Progress" && return 0
  jira_transition "$1" "To Do" && jira_transition "$1" "In Progress"
}

# jira_add_comment KEY TEXT: returns 0 when Jira accepted the comment (it answers 201).
jira_add_comment() {
  jq -n --arg body "$2" '{body: $body}' | tr -d '\r' > "$JIRA_TMP/comment.json"
  jira_request POST "/rest/api/2/issue/$1/comment" "$JIRA_TMP/comment.json"
  [ "$JIRA_STATUS" = 201 ] || [ "$JIRA_STATUS" = 200 ]
}
