# Peripheral log

## 2026-11-23: gRPC build setup (pom.xml)

**Done:** added `grpc-bom` (1.85.1), `grpc-netty-shaded`, `grpc-protobuf`, `grpc-stub`, `protobuf-java` (4.36.2) and `annotations-api` (provided). Added `os-maven-plugin` (extension) and `protobuf-maven-plugin` so every `.proto` in `src/main/proto/` generates message classes and gRPC stubs at `mvn compile`. Added `ServicesResourceTransformer` to the shade plugin. Verified with a throwaway `.proto` (removed afterwards); `worker.proto` itself is core and written by the owner.

**Why:** the contract is the owner's work, but turning it into Java classes is build plumbing. The shade transformer is needed because gRPC finds its name resolvers through `META-INF/services` files, and shading overwrites duplicates, which breaks channels at runtime in the fat jar.

**Other options:**
- `protoc` installed on the machine: shorter pom, but every contributor and CI must install the same version. The Maven plugin downloads a pinned binary instead.
- `io.github.ascopes:protobuf-maven-plugin`: newer, can use a system protoc, but 0.6.1 xolstice is the common reference most guides use.
- Gradle protobuf plugin: not applicable, project is Maven.
- `grpc-netty` (non-shaded) instead of `grpc-netty-shaded`: smaller jar but risks Netty version clashes with other libraries. Shaded avoids that.

## 2026-11-25: makefile for the multi-module layout

**Done:** `bundle` still runs `mvn clean package` from the parent, which builds all three modules in order. `run` and `mcp-inspector` now point at `mcp-client/target/mcp-client-1.0-SNAPSHOT.jar`. Added `run-worker` for `mcp-worker/target/mcp-worker-1.0-SNAPSHOT.jar`. The jar paths are variables at the top.

**Why:** each executable module builds its own shaded jar, so one jar path no longer works.

**Other options:**
- `mvn -pl mcp-client,mcp-worker -am package`: skips building `mcp-api` as a separate step, but the reactor already builds it first, so plain `package` is equivalent and simpler.
- A `make` target that starts both processes: hides which process owns which log stream. Run each in its own terminal for now.

## 2026-12-04: two workers in Docker Compose

**Done:** in `infra/docker-compose.yml`, pointed the build at `infra/Dockerfile`, gave the workers `env_file: .env.docker` with `REDIS_HOST=redis`, mounted `DOCS_DIR` read-only at the same path as on the host, removed two duplicated `depends_on`, and pinned the project name so the old Redis volume is reused. Added `.dockerignore` (keeps `target/` and env files out of the build) and `make up`, `down`, `logs`.

**Why:** the build could not find the Dockerfile, the workers had no Redis settings, and the client sends file paths, which a container cannot see without a mount. Ports stay 50051 inside each container and 50051/50052 on the host, so the worker port needs no configuration.

**Other options:**
- Send file bytes over gRPC: no shared filesystem needed, but changes the RPC contract (core) and large files need streaming.
- `docker compose up --scale`: less YAML, but host ports become unpredictable for a static address list.
- Run two jars on the host: no Docker, but needs a configurable worker port.

**Follow-up:** `make` now passes `--env-file infra/.env.docker`. `env_file:` only sets variables inside the container; `${...}` in the YAML is read from the shell, `infra/.env` or `--env-file`. Renaming the file to `infra/.env` would also work, but would mean two env files or renaming the `env_file:` entry.

## 2026-12-04: XLSX parsing opens the file read-only (worker)

**Done:** `XLSXParsingService` opens the package with `PackageAccess.READ`.

**Why:** `new XSSFWorkbook(file)` opens read-write and saves on close. A successful conversion changed the input file's checksum, and failed on a read-only mount.

**Other options:**
- `new XSSFWorkbook(InputStream)`: never writes either, but loads the whole package into memory first.
- Mount the folder read-write: hides the bug and keeps rewriting user files.
