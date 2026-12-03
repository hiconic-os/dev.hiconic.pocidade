#!/usr/bin/env bash

set -euo pipefail

if [[ $# -ne 6 ]]; then
  echo "Usage: $0 <setup-dependency> <application-dir> <overlay-dir> <base-image> <customization> <stage>" >&2
  exit 2
fi

dependency=$1
application_dir=$2
overlay_dir=$3
base_image=$4
customization=$5
stage=$6

if [[ "$dependency" != *:*#* ]]; then
  echo "Invalid RX setup dependency '$dependency'; expected group:artifact#version" >&2
  exit 1
fi

coordinates=${dependency%%#*}
dependency_version=${dependency#*#}
group_id=${coordinates%%:*}
entry_artifact_id=${coordinates##*:}
app_artifact_id=${entry_artifact_id}-app

mkdir -p "$application_dir/src"
mkdir -p "$application_dir/conf"
printf 'reflex.application.artifact: "%s:%s"\n' "$group_id" "$entry_artifact_id" \
  > "$application_dir/conf/properties.application-artifact-100.yaml"
cat > "$application_dir/build.xml" <<'EOF'
<?xml version="1.0" encoding="UTF-8" standalone="no"?>
<project xmlns:bt="antlib:com.braintribe.build.ant.tasks" basedir="." default="build-docker">
    <property environment="env"/>
    <property name="docker.image.names" value="${env.PIPELINE_IMAGE_NAMES}"/>
    <property name="docker.image.push" value="false"/>
    <property name="docker.image.pull" value="true"/>
    <bt:import artifact="com.braintribe.devrock.ant:rx-application-ant-script#1.0" useCase="DEVROCK"/>
</project>
EOF
cat > "$application_dir/pom.xml" <<EOF
<project xmlns="http://maven.apache.org/POM/4.0.0">
    <modelVersion>4.0.0</modelVersion>
    <groupId>${group_id}</groupId>
    <artifactId>${app_artifact_id}</artifactId>
    <version>0.0.0-pipeline</version>
    <properties>
        <dockerBaseImage>${base_image}</dockerBaseImage>
        <dockerExposedPorts>80</dockerExposedPorts>
        <dockerEnvironment>CUSTOMIZATION_NAME=${customization};CUSTOMIZATION_STAGE=${stage}</dockerEnvironment>
    </properties>
    <dependencies>
        <dependency>
            <groupId>${group_id}</groupId>
            <artifactId>${entry_artifact_id}</artifactId>
            <version>${dependency_version}</version>
        </dependency>
    </dependencies>
</project>
EOF

# Stage-owned resources must participate in configuration assembly. Copying them
# into dist/application afterwards leaves modeled configuration unchanged.
if [[ -d "$overlay_dir" ]]; then
  mkdir -p "$application_dir/resources"
  cp -a "$overlay_dir/." "$application_dir/resources/"
fi

(cd "$application_dir" && hc assemble-image)

packaged_solutions="$application_dir/dist/application/packaged-solutions.txt"
coordinate_prefix="${group_id}:${entry_artifact_id}#"
resolved_version=$(awk -v prefix="$coordinate_prefix" \
  'index($0, prefix) == 1 { print substr($0, length(prefix) + 1); exit }' \
  "$packaged_solutions")
if [[ -z "$resolved_version" ]]; then
  echo "Assembled solution ${group_id}:${entry_artifact_id} not found in $packaged_solutions" >&2
  exit 1
fi

selected_jar="$application_dir/dist/application/lib/${entry_artifact_id}-${resolved_version}.jar"
if [[ ! -f "$selected_jar" ]] || ! jar tf "$selected_jar" | grep -Fx 'META-INF/artifact-descriptor.properties' >/dev/null; then
  echo "RX application artifact ${group_id}:${entry_artifact_id}#${resolved_version} has no classpath descriptor in the assembled image: $selected_jar" >&2
  exit 1
fi
if jar tf "$selected_jar" | grep -Fx 'META-INF/classpath-index.txt' >/dev/null; then
  echo "RX application artifact ${group_id}:${entry_artifact_id}#${resolved_version} still contains mirrored resources in the assembled image: $selected_jar" >&2
  exit 1
fi

{
  echo "group_id=$group_id"
  echo "artifact_id=$entry_artifact_id"
  echo "artifact_version=$resolved_version"
  echo "timestamp=$(date +%y%m%d-%H%M)"
} >> "${GITHUB_OUTPUT:?GITHUB_OUTPUT must be set by GitHub Actions}"
