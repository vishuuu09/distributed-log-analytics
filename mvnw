#!/bin/sh
# ----------------------------------------------------------------------------
# Licensed to the Apache Software Foundation (ASF) under one
# or more contributor license agreements.  See the NOTICE file
# distributed with this work for additional information
# regarding copyright ownership.  The ASF licenses this file
# to you under the Apache License, Version 2.0 (the
# "License"); you may not use this file except in compliance
# with the License.  You may obtain a copy of the License at
#
#    https://www.apache.org/licenses/LICENSE-2.0
#
# Unless required by applicable law or agreed to in writing,
# software distributed under the License is distributed on an
# "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
# KIND, either express or implied.  See the License for the
# specific language governing permissions and limitations
# under the License.
# ----------------------------------------------------------------------------

set -e

# Setup Maven version 3.9.6
MVER="3.9.6"
MAVEN_HOME="${HOME}/.m2/wrapper/dists/apache-maven-${MVER}"

if [ ! -d "${MAVEN_HOME}" ]; then
  echo "Downloading Maven ${MVER}..."
  mkdir -p "${MAVEN_HOME}"
  URL="https://repo.maven.apache.org/maven2/org/apache/maven/apache-maven/${MVER}/apache-maven-${MVER}-bin.tar.gz"
  if command -v curl >/dev/null 2>&1; then
    curl -sSfL "${URL}" | tar xz -C "${MAVEN_HOME}" --strip-components=1
  elif command -v wget >/dev/null 2>&1; then
    wget -qO- "${URL}" | tar xz -C "${MAVEN_HOME}" --strip-components=1
  else
    echo "Error: Neither curl nor wget is available." >&2
    exit 1
  fi
fi

EXEC="${MAVEN_HOME}/bin/mvn"
exec "${EXEC}" "$@"
