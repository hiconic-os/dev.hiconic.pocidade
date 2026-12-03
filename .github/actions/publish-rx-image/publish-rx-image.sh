#!/usr/bin/env bash

set -euo pipefail

if (( $# < 3 )); then
	echo "Usage: $0 <application-dir> <source-repository-url> <target-image>..." >&2
	exit 2
fi

application_dir=$1
source_repository_url=$2
shift 2
target_images=("$@")

if [[ $source_repository_url != https://github.com/*/* ]]; then
	echo "Invalid GitHub source repository URL: $source_repository_url" >&2
	exit 2
fi

# The first image pushed to GHCR already needs the source label for automatic
# repository association and package permission inheritance.
intermediate_image="rx-image-build:${GITHUB_RUN_ID:-local}-${GITHUB_RUN_ATTEMPT:-0}"
(
	cd "$application_dir"
	PIPELINE_IMAGE_NAMES="$intermediate_image" hc build-image
)

metadata_context=$(mktemp -d)
trap 'rm -rf "$metadata_context"' EXIT
printf 'ARG SOURCE_IMAGE=scratch\nFROM ${SOURCE_IMAGE}\n' > "$metadata_context/Dockerfile"

tag_arguments=()
for image in "${target_images[@]}"; do
	tag_arguments+=(--tag "$image")
done

# Only image metadata changes. Docker reuses the application image layers.
docker build \
	--provenance=false \
	--build-arg "SOURCE_IMAGE=$intermediate_image" \
	--label "org.opencontainers.image.source=$source_repository_url" \
	"${tag_arguments[@]}" \
	"$metadata_context"

for image in "${target_images[@]}"; do
	docker push "$image"
done
