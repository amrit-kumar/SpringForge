#!/usr/bin/env bash
#
# Stages a SpringForge release (SF-20): the parent, the BOM and every starter at one version, in a Maven repository
# layout under target/staging. It publishes nothing - no registry, no tag, no push. Deploying the staged files anywhere
# is a decision for whoever holds the credentials.
#
#   ./scripts/release.sh 0.1.0

set -euo pipefail
cd "$(dirname "$0")/.."

VERSION="${1:-}"
[[ "$VERSION" =~ ^[0-9]+\.[0-9]+\.[0-9]+$ ]] || { echo "usage: $0 MAJOR.MINOR.PATCH" >&2; exit 2; }

VERSIONS=org.codehaus.mojo:versions-maven-plugin:2.18.0

# versions:set leaves a backup beside every pom it changes, and revert puts them back on the way out whatever happened
# in between - so the poms end exactly as they began, uncommitted edits included. Restoring from git instead would take
# those edits with it.
restore() { mvn -q "$VERSIONS:revert"; }
trap restore EXIT

# An absolute file URL; on Windows the path starts with a drive letter and needs a third slash.
STAGING="$(pwd -W 2>/dev/null || pwd)/target/staging"
URL="file://$STAGING"
[[ "$STAGING" == [A-Za-z]:* ]] && URL="file:///$STAGING"

mvn -q "$VERSIONS:set" -DnewVersion="$VERSION" -DprocessAllModules=true

# deploy runs the whole build first, the architecture check included. The example application and the check itself set
# maven.deploy.skip: they are not libraries anyone should depend on.
mvn -q clean deploy -DaltDeploymentRepository="staging::$URL"

echo "staged SpringForge $VERSION under target/staging:"
find "$STAGING" -name "*.pom" -o -name "*.jar" | sed "s#^$STAGING/##" | sort
