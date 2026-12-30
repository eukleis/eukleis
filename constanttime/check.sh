#!/bin/sh
# Usage: constanttime/check.sh <program>
#
# Runs each case of the program under Valgrind. The secrets of a case are in memory that Valgrind
# takes for uninitialised, so it reports each branch and each memory address that depends on them.
# accepted.supp lists the reports that show no secret. Any other report fails the check.
#
# Then runs each case as a control, with a branch on its result. Valgrind has to report that one.
set -u

program=$1
folder=$(dirname "$0")
reported=99
failed=0

# With the expensive checks, Valgrind follows an addition bit by bit. It needs that to see from one
# bit that a private key or a nonce is below n. secretNumber in Secret.kt describes this bit.
under_valgrind() {
    valgrind --quiet --error-exitcode=$reported --num-callers=30 --malloc-fill=0 \
        --expensive-definedness-checks=yes --suppressions="$folder/accepted.supp" "$program" "$@" 2>&1
}

cases=$("$program") || exit 1
[ -n "$cases" ] || { echo "The program has no cases."; exit 1; }

for case in $cases; do
    output=$(under_valgrind "$case")
    code=$?
    control_output=$(under_valgrind "$case" control)
    control_code=$?
    if [ $code -eq $reported ]; then
        echo "FAILED $case: a branch or an address depends on a secret"
        echo "$output"
        failed=1
    elif [ $code -ne 0 ]; then
        echo "FAILED $case: the program ended with the code $code"
        echo "$output"
        failed=1
    elif [ $control_code -ne $reported ]; then
        echo "FAILED $case: Valgrind did not report the branch of the control, which ended with the code $control_code"
        echo "$control_output"
        failed=1
    else
        echo "ok $case"
    fi
done
exit $failed
