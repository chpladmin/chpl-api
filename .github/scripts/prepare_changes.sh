#!/usr/bin/env bash
# Prepares the dependency changes for a selection on a checkout of staging (OCD-5609).
#
# It edits poms in the checkout and runs the build and tests. It does not branch, commit, push or
# open a PR: that is for the caller, which finds everything it needs in --out-dir.
#
# This repository is public, so in CI the output is world-readable: it prints counts and the build
# result only. The build log stays in --out-dir and is never printed.
#
# Usage:
#   prepare_changes.sh --selection selection.json --repo-root DIR --out-dir DIR [--ticket OCD-nnnn] [--no-build]
#
#   --selection  the JSON written by select_fixes.sh (only its eligible list is used)
#   --repo-root  a clean git checkout of staging; refused when it has uncommitted changes
#   --out-dir    receives the results below
#   --ticket     the Jira key named in the commit message and PR body (default: the placeholder OCD-nnnn)
#   --no-build   edit the poms but do not run the build and tests
#
# The scan reads the repository's default branch (staging), but the poms can change between the scan
# and the fix, and a scan may have read a different checkout. Each bump is therefore re-checked
# against the poms in this checkout, and kept only when staging declares the package with exactly
# the version that was scanned. A version is changed where it is written: the
# literal in the dependency, or the property it points to (searched in the same pom, then each
# parent pom).
#
# Written to --out-dir:
#   changes.json         applied bumps with the lines edited, the bumps that were not applied and why
#                        (skipped_not_on_staging, skipped_unbumpable), and the build result
#   changes.diff         the edits as a diff (only when something was applied)
#   commit-message.txt   neutral commit message, the ticket in the body  (only when something was applied)
#   pr-title.txt         PR title, led by the ticket                      (only when something was applied)
#   pr-body.md           neutral PR body listing each bump                (only when something was applied)
#   build.log            the build and test output (only when the build ran)
# The commit message and PR text carry no CVE ids, severities or labels: the repository is public.
#
# Exit status: 0 done (including "nothing to apply"), 1 the build or tests failed (the edits and the
# diff are kept), 2 bad usage or setup.
set -u
set -o pipefail

HERE=$(cd "$(dirname "$0")" && pwd)
# shellcheck source=lib_autofix.sh
. "$HERE/lib_autofix.sh"

usage() {
  echo "usage: prepare_changes.sh --selection FILE --repo-root DIR --out-dir DIR [--ticket OCD-nnnn] [--no-build]" >&2
  exit 2
}

SELECTION=
REPO_ROOT=
OUT_DIR=
TICKET=OCD-nnnn
BUILD=1
while [ $# -gt 0 ]; do
  case $1 in
    --selection) SELECTION=${2:-}; shift 2 ;;
    --repo-root) REPO_ROOT=${2:-}; shift 2 ;;
    --out-dir) OUT_DIR=${2:-}; shift 2 ;;
    --ticket) TICKET=${2:-}; shift 2 ;;
    --no-build) BUILD=0; shift ;;
    *) usage ;;
  esac
done
[ -n "$SELECTION" ] && [ -n "$REPO_ROOT" ] && [ -n "$OUT_DIR" ] || usage
[ -f "$SELECTION" ] || { echo "selection not found" >&2; exit 2; }
[ -d "$REPO_ROOT" ] || { echo "repo root not found" >&2; exit 2; }
[[ $TICKET =~ ^OCD-([0-9]+|nnnn)$ ]] || { echo "ticket must look like OCD-1234" >&2; exit 2; }
command -v jq >/dev/null 2>&1 || { echo "missing required tool: jq" >&2; exit 2; }
command -v git >/dev/null 2>&1 || { echo "missing required tool: git" >&2; exit 2; }

REPO_ROOT=${REPO_ROOT%/}
git -C "$REPO_ROOT" rev-parse --is-inside-work-tree >/dev/null 2>&1 || { echo "repo root is not a git checkout" >&2; exit 2; }
# Never edit over someone's work: the poms are changed in place.
[ -z "$(git -C "$REPO_ROOT" status --porcelain)" ] || { echo "the checkout has uncommitted changes" >&2; exit 2; }

mkdir -p "$OUT_DIR" || exit 2
OUT_DIR=$(cd "$OUT_DIR" && pwd)
rm -f "$OUT_DIR"/changes.json "$OUT_DIR"/changes.diff "$OUT_DIR"/commit-message.txt \
      "$OUT_DIR"/pr-title.txt "$OUT_DIR"/pr-body.md "$OUT_DIR"/build.log

workdir=$(mktemp -d) || exit 2
trap 'rm -rf "$workdir"' EXIT

# --- what the poms on staging declare ---------------------------------------------------------
# D lines: a dependency (package, pom, line of its <version>, the version text, empty when it has none).
# P lines: a property (name, pom, line, value). Run from the checkout root so pom names are relative.
(cd "$REPO_ROOT" && find . \( -name bin -o -name target -o -name node_modules -o -name .git \) -prune \
     -o -name pom.xml -print | sed 's|^\./||' | sort) > "$workdir/poms.txt" || exit 2
mapfile -t poms < "$workdir/poms.txt"
: > "$workdir/declarations.tsv"
if [ "${#poms[@]}" -gt 0 ]; then
  read -r -d '' AWK_PROGRAM <<'AWK'
FNR == 1 { inDependency = 0; excluded = 0; inProperties = 0; inProfile = 0 }
{ sub(/\r$/, "") }
/<profile>/ { inProfile = 1 }
/<\/profile>/ { inProfile = 0 }
/<properties>/ { inProperties = 1; next }
/<\/properties>/ { inProperties = 0; next }
inProperties && !inProfile && /^[ \t]*<[A-Za-z0-9._-]+>[^<]*<\/[A-Za-z0-9._-]+>[ \t]*$/ {
  name = $0; sub(/^[ \t]*</, "", name); sub(/>.*$/, "", name)
  value = $0; sub(/^[^>]*>/, "", value); sub(/<.*$/, "", value)
  print "P\t" name "\t" FILENAME "\t" FNR "\t" value
  next
}
/<exclusions>/ { excluded = 1 }
/<\/exclusions>/ { excluded = 0; next }
/<dependency>/ { inDependency = 1; group = ""; artifact = ""; version = ""; versionLine = 0 }
inDependency && !excluded && /<groupId>/ {
  group = $0; sub(/^.*<groupId>[ \t]*/, "", group); sub(/[ \t]*<\/groupId>.*$/, "", group)
}
inDependency && !excluded && /<artifactId>/ {
  artifact = $0; sub(/^.*<artifactId>[ \t]*/, "", artifact); sub(/[ \t]*<\/artifactId>.*$/, "", artifact)
}
inDependency && !excluded && /<version>/ {
  version = $0; sub(/^.*<version>[ \t]*/, "", version); sub(/[ \t]*<\/version>.*$/, "", version); versionLine = FNR
}
/<\/dependency>/ {
  if (inDependency && group != "" && artifact != "") print "D\t" group ":" artifact "\t" FILENAME "\t" versionLine "\t" version
  inDependency = 0
}
AWK
  (cd "$REPO_ROOT" && awk "$AWK_PROGRAM" "${poms[@]}") > "$workdir/declarations.tsv" || exit 2
fi
# --- which bumps can be applied, and where ----------------------------------------------------
# One jq call does the whole job (reading the declarations, resolving versions, deciding): every
# process start is slow under Git Bash on Windows.
read -r -d '' JQ_PROGRAM <<'JQ'
($tsv | gsub("\r"; "") | split("\n") | map(select(length > 0) | split("\t"))) as $rows
| [$rows[] | select(.[0] == "D") | {package: .[1], file: .[2], line: (.[3] | tonumber), version: (.[4] // "")}] as $decls
| [$rows[] | select(.[0] == "P") | {name: .[1], file: .[2], line: (.[3] | tonumber), value: (.[4] // "")}] as $props
| ($selection[0].eligible // []) as $bumps
| def parts: [scan("[0-9]+|[A-Za-z]+") | (tonumber? // .)];
# The pom that holds the properties of this pom's parent: chpl/chpl-service/pom.xml -> chpl/pom.xml.
def parent($file):
  ($file | split("/")) as $p | if ($p | length) < 2 then null else (($p[0:-2]) + ["pom.xml"]) | join("/") end;
def findProp($file; $name):
  if $file == null then null
  else ([$props[] | select(.file == $file and .name == $name)] | first) // findProp(parent($file); $name)
  end;
# Where the version of one declaration is actually written.
def resolve:
  . as $d
  | if $d.version == "" then {kind: "none"}
    elif ($d.version | test("^\\$\\{.*\\}$")) then
      ($d.version | .[2:-1]) as $name
      | (findProp($d.file; $name)) as $p
      | if $p == null then {kind: "unresolved"}
        else {kind: "versioned", file: $p.file, line: $p.line, current: $p.value, via: "property:\($name)"} end
    else {kind: "versioned", file: $d.file, line: $d.line, current: $d.version, via: "literal"} end;
def evaluate:
  . as $b
  | ([$decls[] | select(.package == $b.package) | resolve]) as $found
  | ($found | map(select(.kind == "versioned"))) as $versioned
  | if ($found | length) == 0 then
      {status: "not_on_staging", reason: "not declared in a pom on staging"}
    elif ($versioned | length) == 0 then
      {status: "unbumpable",
       reason: (if any($found[]; .kind == "unresolved") then "version property is not defined in a pom"
                else "version is managed by a BOM or parent, not set in a pom" end)}
    else
      ($versioned | map(.current) | unique) as $current
      | if $current == [$b.installed] then
          {status: "ok", edits: ($versioned | map({file, line, old: .current, new: $b.target, via}) | unique)}
        elif ($current | all(.[]; parts >= ($b.target | parts))) then
          {status: "not_on_staging", reason: "already at or above the target version on staging"}
        else
          {status: "not_on_staging",
           reason: "staging declares a different version (\($current | join(", "))) than the one scanned"}
        end
    end;

($bumps | map(. + evaluate)) as $evaluated
# Two bumps that write to the same line must agree on the new value.
| ([$evaluated[] | select(.status == "ok") | . as $b | .edits[] | {file, line, new, package: $b.package}]
   | group_by([.file, .line]) | map(select((map(.new) | unique | length) > 1) | map(.package)) | add // [] | unique) as $conflicting
| ($evaluated | map(if .status == "ok" and (.package | IN($conflicting[]))
                   then {package, installed, target, status: "unbumpable",
                         reason: "conflicting targets for a property shared with another bump"}
                   else . end)) as $final
| {applied: [$final[] | select(.status == "ok") | {package, installed, target, edits}],
   skipped_not_on_staging: [$final[] | select(.status == "not_on_staging") | {package, installed, target, reason}],
   skipped_unbumpable: [$final[] | select(.status == "unbumpable") | {package, installed, target, reason}],
   edits: ([$final[] | select(.status == "ok") | .edits[]] | unique_by([.file, .line]))}
JQ
plan=$(jq_text -nc --rawfile tsv "$(native_path "$workdir/declarations.tsv")" \
         --slurpfile selection "$(native_path "$SELECTION")" "$JQ_PROGRAM") \
  || { echo "could not work out the changes (is the selection valid?)" >&2; exit 2; }

# The edits, the bump lines for the texts, and the counts, in one call: E, B and C lines.
mapfile -t plan_lines < <(jq_text -r '(.edits[] | ["E", .file, (.line | tostring), .old, .new] | @tsv),
    (.applied | sort_by(.package)[] | ["B", "\(.package): \(.installed) -> \(.target)"] | @tsv),
    (["C", (.applied | length), (.skipped_not_on_staging | length), (.skipped_unbumpable | length)] | @tsv)' <<< "$plan")
edits=()
: > "$workdir/bumps.txt"
applied_count=0 not_on_staging_count=0 unbumpable_count=0
for plan_line in "${plan_lines[@]}"; do
  IFS=$'\t' read -r kind first second third fourth <<< "$plan_line"
  case $kind in
    E) edits+=("$plan_line") ;;
    B) printf '%s\n' "$first" >> "$workdir/bumps.txt" ;;
    C) applied_count=$first not_on_staging_count=$second unbumpable_count=$third ;;
  esac
done

# --- apply the edits --------------------------------------------------------------------------
# replace_version FILE LINE OLD NEW: changes >OLD< to >NEW< on one line and leaves every other byte
# alone, including carriage returns and a missing final newline. sed is not used: Git for Windows'
# sed strips carriage returns, which would make every line of a CRLF pom show up in the diff.
replace_version() {
  local file=$1 line=$2 old=$3 new=$4 content last_has_newline=1
  [ -z "$(tail -c 1 "$file")" ] || last_has_newline=0
  mapfile -t content < "$file"
  local current=${content[line - 1]:-}
  [[ $current == *">$old<"* ]] || return 1
  content[line - 1]=${current/">$old<"/">$new<"}
  if [ "$last_has_newline" = 1 ]; then
    printf '%s\n' "${content[@]}" > "$file"
  else
    printf '%s\n' "${content[@]:0:${#content[@]} - 1}" > "$file"
    printf '%s' "${content[${#content[@]} - 1]}" >> "$file"
  fi
}

edit_count=${#edits[@]}
if [ "$edit_count" -gt 0 ]; then
  for edit in "${edits[@]}"; do
    # A pom path never contains a tab, and the versions are checked below, so splitting on tabs is safe.
    IFS=$'\t' read -r _ file line old new <<< "$edit"
    for version in "$old" "$new"; do
      [[ $version =~ ^[A-Za-z0-9._+-]+$ ]] || { echo "unexpected version format" >&2; exit 2; }
    done
    replace_version "$REPO_ROOT/$file" "$line" "$old" "$new" || { echo "could not edit a pom" >&2; exit 2; }
  done
  git -C "$REPO_ROOT" diff --quiet && { echo "the edits changed nothing" >&2; exit 2; }
fi

# --- the diff and the public texts ------------------------------------------------------------
build_status="not run"
build_seconds=0
if [ "$edit_count" -gt 0 ]; then
  git -C "$REPO_ROOT" diff --no-color > "$OUT_DIR/changes.diff"

  {
    echo "build: Update Maven dependencies"
    echo
    sed 's/^/* /' "$workdir/bumps.txt"
    echo
    echo "$TICKET"
  } > "$OUT_DIR/commit-message.txt"
  echo "$TICKET: Update Maven dependencies" > "$OUT_DIR/pr-title.txt"
  {
    echo "Updates dependency versions."
    echo
    sed 's/^/- /' "$workdir/bumps.txt"
    echo
    echo "$TICKET"
  } > "$OUT_DIR/pr-body.md"

  if [ "$BUILD" = 1 ]; then
    start=$SECONDS
    if (cd "$REPO_ROOT" && mvn -B test --file chpl/pom.xml > "$OUT_DIR/build.log" 2>&1); then
      build_status=passed
    else
      build_status=failed
    fi
    build_seconds=$((SECONDS - start))
  fi
fi

jq_text --arg status "$build_status" --argjson seconds "$build_seconds" \
  'del(.edits) | . + {build: {status: $status, seconds: $seconds}}' <<< "$plan" > "$OUT_DIR/changes.json" || exit 2

# Counts only: this output ends up in the public workflow log.
echo "applied=$applied_count skipped_not_on_staging=$not_on_staging_count skipped_unbumpable=$unbumpable_count build=$build_status"
[ "$build_status" != failed ] || exit 1
exit 0
