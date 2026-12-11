#!/usr/bin/env bash
# Builds the Teams card for the automated dependency fixes from result.json (OCD-5609).
#
# The card goes in the nightly digest next to the scan cards: card-90.json sorts after them, and
# post_cards.sh posts every card-*.json in the folder in order. It says what the run did and lists
# every finding left for a person, including the ones skipped because the only fix is a major
# version change. Teams is private, so the card names packages and CVEs; this repository is
# public, so this script's own output is counts only.
#
# Usage:   autofix_card.sh --result result.json --out cards/card-90.json [--title TEXT]
#   --result  the JSON written by cve_autofix.sh
#   --out     the card file to write (its folder is created)
#   --title   the card heading (default "Automated dependency fixes"); the nightly run adds the
#             repository name so the channel shows which project the card is from
#
# Each list is capped (15 items, then "and N more"). A message must stay under what Teams accepts
# (about 28 KB), so the cap shrinks until the card fits.
#
# Exit status: 0 done, 2 bad usage or an unreadable result.
set -u
set -o pipefail

HERE=$(cd "$(dirname "$0")" && pwd)
# shellcheck source=lib_autofix.sh
. "$HERE/lib_autofix.sh"

usage() {
  echo "usage: autofix_card.sh --result FILE --out FILE [--title TEXT]" >&2
  exit 2
}

RESULT=
OUT=
TITLE="Automated dependency fixes"
while [ $# -gt 0 ]; do
  case $1 in
    --result) RESULT=${2:-}; shift 2 ;;
    --out) OUT=${2:-}; shift 2 ;;
    --title) TITLE=${2:-}; shift 2 ;;
    *) usage ;;
  esac
done
[ -n "$RESULT" ] && [ -n "$OUT" ] || usage
[ -f "$RESULT" ] || { echo "result not found" >&2; exit 2; }
command -v jq >/dev/null 2>&1 || { echo "missing required tool: jq" >&2; exit 2; }
jq -e . "$(native_path "$RESULT")" >/dev/null 2>&1 || { echo "result is not valid JSON" >&2; exit 2; }

CARD_BYTE_LIMIT=27000
mkdir -p "$(dirname "$OUT")" || exit 2

read -r -d '' PROGRAM <<'JQ'
# Escape what Teams would read as markdown.
def md: gsub("(?<c>[\\\\*_\\[\\]])"; "\\" + .c);
def block($text; $options): {type: "TextBlock", text: $text, wrap: true} + $options;
def plural($n; $one; $many): if $n == 1 then $one else $many end;
def cveList: (.cves // []) | map(.id) | .[0:3] | join(", ") | if . == "" then "" else " (\(. | md))" end;
def section($title; $items; f):
  if ($items | length) == 0 then []
  else [block("**\($title)** (\($items | length))"; {spacing: "Medium"})]
       + ($items[0:$cap] | map(block(f; {spacing: "None"})))
       + (if ($items | length) > $cap
          then [block("...and \($items | length - $cap) more"; {isSubtle: true, spacing: "None"})] else [] end)
  end;

. as $r
| ($r.applied | length) as $n
| (if $r.pull_request then "[pull request](\($r.pull_request))" else null end) as $pr
| (if $r.outcome == "completed" then
     block("Ticket \($r.ticket | md) and \($pr): \($n) \(plural($n; "bump"; "bumps")) applied and pushed to development."; {spacing: "Medium", color: "Good"})
   elif $r.outcome == "failed" and $r.ticket != null then
     block("Stopped at step: \($r.failed_step | md). Ticket \($r.ticket | md) is labelled cve-automation-failed."
           + (if $pr != null then " A \($pr) was opened." else "" end); {spacing: "Medium", color: "Attention"})
   elif $r.outcome == "failed" then
     block("Stopped at step: \(($r.failed_step // "unknown") | md) before a ticket was created. The run failed."; {spacing: "Medium", color: "Attention"})
   elif $r.outcome == "dry_run" then
     block("Dry run: would create a ticket for \($n) \(plural($n; "bump"; "bumps"))."; {spacing: "Medium"})
   else
     block("Nothing to fix automatically."; {spacing: "Medium"})
   end) as $headline
| ([block("**\($title | md)**"; {size: "Medium"}),
     block("[Open the run](\($r.run_url))"; {}),
     $headline]
   + (if $r.outcome == "dry_run" and $r.tickets_checked == false
      then [block("Existing tickets were not checked (Jira is not connected), so some of these bumps may already have a ticket."; {color: "Warning", spacing: "None"})]
      else [] end)
   + section("Applied"; $r.applied; "\(.package | md) \(.installed | md) -> \(.target | md)")
   + section("Major version change (manual review)"; $r.skipped_major;
             "\(.package | md) \(.installed | md) -> only fixed in \((.fixed_versions // []) | join(", ") | md)\(cveList)")
   + section("Not declared in a pom (manual fix)"; $r.skipped_transitive;
             "\(.package | md) \(.installed | md) -> \(.target | md)\(cveList)")
   + section("Version managed by a BOM (manual fix)"; $r.skipped_unbumpable;
             "\(.package | md) \(.installed | md) -> \(.target | md): \(.reason | md)")
   + section("Not needed on staging"; $r.skipped_not_on_staging;
             "\(.package | md) \(.installed | md) -> \(.target | md): \(.reason | md)")
   + section("Already has a ticket"; $r.skipped_ticketed;
             "\(.package | md) -> \(.target | md)")
   + section("Fix did not qualify"; $r.skipped_other;
             "\(.package | md) \(.installed | md): \(.reason | md)\(cveList)")
   + (if ($r.no_fix // 0) > 0
      then [block("\($r.no_fix) \(plural($r.no_fix; "finding has"; "findings have")) no fix yet."; {isSubtle: true, spacing: "Medium"})]
      else [] end)) as $body
| {type: "message",
   attachments: [{contentType: "application/vnd.microsoft.card.adaptive", contentUrl: null,
                  content: {"$schema": "http://adaptivecards.io/schemas/adaptive-card.json",
                            type: "AdaptiveCard", version: "1.4", body: $body}}]}
JQ

for cap in 15 8 4 2; do
  jq_text -c --argjson cap "$cap" --arg title "$TITLE" "$PROGRAM" "$(native_path "$RESULT")" > "$OUT" \
    || { rm -f "$OUT"; echo "could not build the card" >&2; exit 2; }
  [ "$(wc -c < "$OUT")" -le "$CARD_BYTE_LIMIT" ] && break
done

# Counts only: this output ends up in the public workflow log.
echo "card=written"
