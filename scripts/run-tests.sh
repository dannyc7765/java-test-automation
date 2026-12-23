#!/bin/sh
# Runs the suite, always builds the Allure report, and exits with the suite's own result.
# TEST_GROUPS=api or TEST_GROUPS=ui runs one half. BUILD_DIR changes the output folder.
sh ./mvnw -B -ntp clean test -Dgroups="${TEST_GROUPS:-}" -DbuildDir="${BUILD_DIR:-target}"
result=$?
sh ./mvnw -B -ntp -q allure:report -DbuildDir="${BUILD_DIR:-target}" || echo "Allure report was not generated"
exit $result
