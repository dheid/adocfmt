#!/bin/sh
# Claude Code PreToolUse hook for Bash: refuses "git push" of a branch whose pull request is already
# merged. The merge deletes the branch on origin, and a later push would recreate it.
# Reads the hook input (JSON) from stdin; exit 2 blocks the command. Without jq or gh, or when
# GitHub cannot be reached, it allows the command.

command -v jq > /dev/null 2>&1 || exit 0
command -v gh > /dev/null 2>&1 || exit 0

input=$(cat)
command=$(printf '%s' "$input" | jq -r '.tool_input.command // empty')
directory=$(printf '%s' "$input" | jq -r '.cwd // empty')

# The arguments of the first "git push" in the command, up to the next shell operator.
arguments=$(printf '%s\n' "$command" |
  sed -n 's/^\(.*[;&|(]\)\{0,1\}[[:space:]]*git\([[:space:]]\{1,\}-C[[:space:]]\{1,\}[^[:space:]]*\)\{0,1\}[[:space:]]\{1,\}push\([[:space:]].*\)\{0,1\}$/pushed\3/p' |
  head -n 1 | sed 's/^pushed//; s/[;&|)>].*//')
printf '%s\n' "$command" | grep -Eq '(^|[;&|(])[[:space:]]*git([[:space:]]+-C[[:space:]]+[^[:space:]]+)?[[:space:]]+push([[:space:]]|$|[;&|)])' || exit 0

cd "${directory:-.}" 2> /dev/null || exit 0

# Deleting a branch is fine.
case " $arguments " in
*" --delete "* | *" -d "* | *" :"*) exit 0 ;;
esac

# The branches named after the remote, or the current branch.
remote_seen=
branches=
set -f
for argument in $arguments; do
  case $argument in
  -* | [0-9]) ;;
  *)
    if [ -z "$remote_seen" ]; then
      remote_seen=yes
    else
      branches="$branches ${argument##*:}"
    fi
    ;;
  esac
done
[ -n "$branches" ] || branches=HEAD

for branch in $branches; do
  [ "$branch" = HEAD ] && branch=$(git branch --show-current 2> /dev/null)
  branch=${branch#refs/heads/}
  [ -n "$branch" ] && [ "$branch" != main ] || continue
  states=$(gh pr list --head "$branch" --state all --json number,state \
    --jq '.[] | "\(.state) \(.number)"' 2> /dev/null) || continue
  case $states in
  *OPEN*) continue ;;
  *MERGED*)
    number=$(printf '%s\n' "$states" | sed -n 's/^MERGED //p' | head -n 1)
    echo "Refused: pull request #$number of branch '$branch' is already merged, so this push would" \
      "recreate the branch on origin. Start a new branch from origin/main" \
      "(git fetch origin && git switch -c <name> origin/main) and move your commits there." >&2
    exit 2
    ;;
  esac
done
exit 0
