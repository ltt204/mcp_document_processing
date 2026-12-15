CLIENT_JAR = mcp-client/target/mcp-client-1.0-SNAPSHOT.jar
WORKER_JAR = mcp-worker/target/mcp-worker-1.0-SNAPSHOT.jar

bundle:
	mvn clean package


bundle-ntest:
	mvn clean package -DskipTests


run:
	java -jar $(CLIENT_JAR)

run-worker:
	java -jar $(WORKER_JAR)

# Folder the containerised workers can read: make up DOCS_DIR=/absolute/path
DOCS_DIR ?= $(CURDIR)/mcp-client/src/test/resources
COMPOSE = DOCS_DIR="$(DOCS_DIR)" docker compose --env-file infra/.env.docker -f infra/docker-compose.yml

up:
	$(COMPOSE) up -d --build

up-recreate:
	$(COMPOSE) up -d --force-recreate

down:
	$(COMPOSE) down

logs:
	$(COMPOSE) logs -f worker-1 worker-2

mcp-inspector:
	npx --yes --package=@modelcontextprotocol/inspector mcp-inspector java -Dorg.slf4j.simpleLogger.defaultLogLevel=info -Dorg.slf4j.simpleLogger.showDateTime=true -jar $(CLIENT_JAR)
