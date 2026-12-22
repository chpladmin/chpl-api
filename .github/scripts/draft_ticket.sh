#!/usr/bin/env bash
# Drafts the Jira ticket the nightly workflow would create for a selection (OCD-5609).
# Creates nothing in Jira: it only writes two files into --out-dir.
#
# The ticket defines only the change the workflow will make, i.e. the eligible bumps. Everything
# the selection skipped (major version changes, packages no pom declares, bumps that already have
# a ticket, findings that did not qualify, findings with no fix) is left out; it is reported in
# the Teams digest instead.
#
# This repository is public, so in CI the output of this script is world-readable: it prints
# counts only. The draft names packages and CVEs and must stay on the runner (or on the
# developer's machine); the Jira ticket is where that detail is meant to live.
#
# Usage:
#   draft_ticket.sh --selection selection.json --run-url URL --out-dir DIR [--date YYYY-MM-DD]
#
#   --selection  the JSON written by select_fixes.sh
#   --run-url    link to the workflow run, shown in the ticket (the ticket is tied to the run)
#   --out-dir    receives ticket-draft.json (the Jira create-issue payload, with the description in
#                Jira wiki markup) and ticket-draft.md (a markdown preview of the same fields)
#   --date       scan date shown in the summary (default: today)
#
# When the selection has nothing eligible, no draft is written and any draft left in --out-dir by
# an earlier run is removed.
#
# Exit status: 0 done, 2 bad usage or setup.
set -u
set -o pipefail

usage() {
  echo "usage: draft_ticket.sh --selection FILE --run-url URL --out-dir DIR [--date YYYY-MM-DD]" >&2
  exit 2
}

SELECTION=
RUN_URL=
OUT_DIR=
SCAN_DATE=$(date +%Y-%m-%d)
while [ $# -gt 0 ]; do
  case $1 in
    --selection) SELECTION=${2:-}; shift 2 ;;
    --run-url) RUN_URL=${2:-}; shift 2 ;;
    --out-dir) OUT_DIR=${2:-}; shift 2 ;;
    --date) SCAN_DATE=${2:-}; shift 2 ;;
    *) usage ;;
  esac
done
[ -n "$SELECTION" ] && [ -n "$RUN_URL" ] && [ -n "$OUT_DIR" ] || usage
[ -f "$SELECTION" ] || { echo "selection not found" >&2; exit 2; }
command -v jq >/dev/null 2>&1 || { echo "missing required tool: jq" >&2; exit 2; }

# Native Windows programs (jq) need Windows paths when this runs under Git Bash.
native_path() { if command -v cygpath >/dev/null 2>&1; then cygpath -w "$1"; else printf '%s' "$1"; fi; }
# jq on Windows ends lines with CRLF; strip the CR so the files and the shell see plain LF.
jq_text() { jq "$@" | tr -d '\r'; }

selection_path=$(native_path "$SELECTION")
jq_text -e 'has("eligible")' "$selection_path" >/dev/null 2>&1 || { echo "selection is not valid" >&2; exit 2; }

draft_json="$OUT_DIR/ticket-draft.json"
draft_md="$OUT_DIR/ticket-draft.md"
rm -f "$draft_json" "$draft_md"

draft=none
if [ "$(jq_text '.eligible | length' "$selection_path")" -gt 0 ]; then
  mkdir -p "$OUT_DIR" || exit 2

  # The same data is rendered twice: as Jira wiki markup for the ticket (the REST API v2 takes wiki
  # markup, not markdown) and as markdown for the preview a person reads.
  read -r -d '' PAYLOAD_PROGRAM <<'JQ'
# One line, with the characters this format would interpret made literal.
def esc: gsub("\r?\n"; " ")
         | if $wiki then gsub("(?<c>[\\[\\]{}|*])"; "\\" + .c) else gsub("\\|"; "\\|") end;
def link($text; $url):
  if $url == "" then $text elif $wiki then "[\($text)|\($url)]" else "[\($text)](\($url))" end;
def code($text): if $wiki then "{{\($text)}}" else "`\($text)`" end;
def bold($text): if $wiki then "*\($text)*" else "**\($text)**" end;
def h2($text): if $wiki then "h2. \($text)" else "## \($text)" end;
def h3($text): if $wiki then "h3. \($text)" else "### \($text)" end;
def cves: map(link(.id | esc; .url)) | join(", ");
def plural($n; $one; $many): if $n == 1 then $one else $many end;
def row: "| " + join(" | ") + " |";
def table($header; $rows):
  if ($rows | length) == 0 then []
  elif $wiki then ["", "|| " + ($header | join(" || ")) + " ||"] + ($rows | map(row))
  else ["", ($header | row), ($header | map("---") | row)] + ($rows | map(row))
  end;

.eligible as $eligible
| ($eligible | length) as $count
| {
    summary: "Update \($count) Maven \(plural($count; "dependency"; "dependencies")) with available security fixes (nightly scan \($date))",
    labels: ([$eligible[] | .label, (.cves[].id)] | unique),
    description: (
      [ "Created automatically by the nightly security scan. Run: \($runUrl)",
        "",
        "The scan reads the \(code("staging")) branch. The updates below are prepared on a new branch off \(code("staging")), opened as a pull request to \(code("staging")), and merged into \(code("development")) when the build and tests pass.",
        "",
        h2("Dependency updates") ]
      + table(["Package", "Installed", "Update to", "Severity", "CVEs"];
              $eligible | map([.package, .installed, .target, .severity, (.cves | cves)]))
      + ["", h3("Details")]
      + ($eligible | map((if $wiki then "* " else "- " end) + bold(.package),
                         (.cves[] | (if $wiki then "** " else "  - " end)
                                    + "\(link(.id | esc; .url)) \(.severity): \(.title | esc)")))
      + [ "",
          h2("What happens next"),
          "",
          "The workflow creates a branch named after this ticket off \(code("staging")) with these version updates, runs the build and tests, and opens one pull request to \(code("staging")). If a step fails, this ticket is labelled \(code("cve-automation-failed")) and a comment names the failed step." ]
      | join("\n")),
    components: [{name: "System-Admin"}],
    priority: {name: "Moderate"}
  }
| {fields: {project: {key: "OCD"}, issuetype: {name: "Task"}, summary, description, components, labels, priority}}
JQ

  jq_text --argjson wiki true --arg runUrl "$RUN_URL" --arg date "$SCAN_DATE" "$PAYLOAD_PROGRAM" "$selection_path" \
    > "$draft_json" || { rm -f "$draft_json"; echo "drafting failed" >&2; exit 2; }
  markdown_description=$(jq_text -r --argjson wiki false --arg runUrl "$RUN_URL" --arg date "$SCAN_DATE" \
    "$PAYLOAD_PROGRAM | .fields.description" "$selection_path") \
    || { rm -f "$draft_json"; echo "drafting failed" >&2; exit 2; }

  jq_text -r --arg description "$markdown_description" '.fields | "# Draft Jira ticket\n\nNothing has been created in Jira. This is what the workflow would create.\n\n"
                + "- Project: \(.project.key)\n- Type: \(.issuetype.name)\n- Component: \(.components | map(.name) | join(", "))\n- Priority: \(.priority.name)\n"
                + "- Summary: \(.summary)\n- Labels: \(.labels | join(", "))\n\n"
                + "## Description\n\n(Shown as markdown for reading. ticket-draft.json holds the same text as Jira wiki markup, which is what is sent.)\n\n\($description)\n"' \
    "$(native_path "$draft_json")" > "$draft_md" || { rm -f "$draft_json" "$draft_md"; echo "drafting failed" >&2; exit 2; }
  draft=written
fi

# Counts only: this output ends up in the public workflow log.
jq_text -r --arg draft "$draft" '"eligible=\(.eligible | length) skipped_major=\(.skipped_major | length) "
            + "skipped_transitive=\(.skipped_transitive | length) skipped_ticketed=\(.skipped_ticketed | length) "
            + "skipped_other=\(.skipped_other | length) no_fix=\(.counts.no_fix) draft=\($draft)"' "$selection_path"
