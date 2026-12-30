#!/bin/sh
# tools/tested.sh <tree>: the number of the iPhone app that iphone.yml built from exactly these files, in a run where every test passed.
# Nothing when there is none, or when GitHub threw it away (after 90 days).
gh api "repos/$GITHUB_REPOSITORY/actions/artifacts?name=optijd-$1.ipa" -q '.artifacts[] | select(.expired | not) | "\(.id) \(.workflow_run.id)"' |
    while read -r app run; do
        if [ "$(gh api "repos/$GITHUB_REPOSITORY/actions/runs/$run" -q .conclusion)" = success ]; then
            echo "$app"
            break
        fi
    done
