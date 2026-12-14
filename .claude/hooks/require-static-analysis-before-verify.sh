#!/bin/sh
# Claude Code PreToolUse hook for Bash: refuses a Maven "verify" without the static analysis in front
# of it. Maven runs SpotBugs and PMD only after all tests, so a finding costs a second run of the
# whole build. Reads the hook input (JSON) from stdin; exit 2 blocks the command. Without jq, it
# allows the command.

command -v jq > /dev/null 2>&1 || exit 0

command=$(jq -r '.tool_input.command // empty')

# Only an invocation of Maven, not a mention of it in a text.
verify='(^|[;&|(]|timeout[[:space:]]+[0-9]+[smh]?)[[:space:]]*(\./)?mvnw?[[:space:]]+([^;&|]*[[:space:]])?verify([[:space:];&|)]|$)'
printf '%s\n' "$command" | grep -Eq "$verify" || exit 0
printf '%s\n' "$command" | grep -Eq 'pmd:check|-Dquick|-Dpmd\.skip|-DskipTests|-Dmaven\.test\.skip' && exit 0

echo "Refused: Maven runs SpotBugs and PMD only after the tests. Run the analysis first, with the" \
  "same -pl and -am: ./mvnw -B test-compile pmd:check pmd:cpd-check spotbugs:check && ./mvnw -B" \
  "verify (AGENTS.md, section 5). -Dquick skips the analysis altogether." >&2
exit 2
