#!/usr/bin/env bash
# SPDX-License-Identifier: Apache-2.0
#
# Licensed under the Apache License, Version 2.0 (the "License");
# you may not use this file except in compliance with the License.
# You may obtain a copy of the License at
#
#     https://www.apache.org/licenses/LICENSE-2.0
#
# Unless required by applicable law or agreed to in writing, software
# distributed under the License is distributed on an "AS IS" BASIS,
# WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
# See the License for the specific language governing permissions and
# limitations under the License.
set -euo pipefail
DEMO_DIR="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)"
APP_DIR="$(cd -- "$DEMO_DIR/../dist/application" && pwd)"
ENV_DIR="$(cd -- "$APP_DIR/../../../../.." && pwd)"
PASSWORD_FILE="$ENV_DIR/runtime/pocidade-local/admin-password"
if [[ ! -f "$PASSWORD_FILE" ]]; then
    echo "Missing local password file: $PASSWORD_FILE" >&2
    echo "Set up the local demo account before starting this launcher." >&2
    exit 1
fi
if [[ -f "$ENV_DIR/runtime/pocidade-local/users-configuration.yaml" ]]; then
    cp -- "$ENV_DIR/runtime/pocidade-local/users-configuration.yaml" "$APP_DIR/conf/users-configuration.yaml"
fi
export POCIDADE_LOCAL_ADMIN_PASSWORD
POCIDADE_LOCAL_ADMIN_PASSWORD="$(cat -- "$PASSWORD_FILE")"
cd -- "$APP_DIR"
exec ./bin/run "$@"
