.PHONY: setup dev dev-deps dev-api dev-web dev-worker dev-worker-docker test lint fmt openapi-validate

NPM_CACHE_DIR := $(CURDIR)/.npm-cache
GRADLE_USER_HOME_DIR := $(CURDIR)/.gradle-home

setup:
	@echo "==> Installing web dependencies (no node_modules committed)"
	@mkdir -p "$(NPM_CACHE_DIR)"
	@NPM_CONFIG_CACHE="$(NPM_CACHE_DIR)" npm --prefix apps/web ci
	@echo "==> Building API"
	@mkdir -p "$(GRADLE_USER_HOME_DIR)"
	@GRADLE_USER_HOME="$(GRADLE_USER_HOME_DIR)" ./gradlew -p apps/api :app:build
	@echo "==> Building media worker"
	@GRADLE_USER_HOME="$(GRADLE_USER_HOME_DIR)" ./gradlew -p apps/worker-media :bootJar

dev: dev-deps
	@./scripts/dev.sh

dev-deps:
	@if command -v docker >/dev/null 2>&1; then \
		docker compose -f infra/docker/docker-compose.yml up -d; \
	else \
		echo "==> Docker not found; skipping dev dependencies (Postgres/Redis/OpenSearch/MinIO)"; \
	fi

dev-api:
	@mkdir -p "$(GRADLE_USER_HOME_DIR)"
	@GRADLE_USER_HOME="$(GRADLE_USER_HOME_DIR)" ./gradlew -p apps/api :app:bootRun

dev-web:
	@npm --prefix apps/web run dev

dev-worker:
	@mkdir -p "$(GRADLE_USER_HOME_DIR)"
	@GRADLE_USER_HOME="$(GRADLE_USER_HOME_DIR)" ./gradlew -p apps/worker-media bootRun

dev-worker-docker:
	@docker compose -f infra/docker/docker-compose.yml --profile worker up -d --build worker-media

test:
	@mkdir -p "$(GRADLE_USER_HOME_DIR)"
	@GRADLE_USER_HOME="$(GRADLE_USER_HOME_DIR)" ./gradlew -p apps/api :app:test
	@GRADLE_USER_HOME="$(GRADLE_USER_HOME_DIR)" ./gradlew -p apps/worker-media test
	@npm --prefix apps/web run typecheck

lint:
	@mkdir -p "$(GRADLE_USER_HOME_DIR)"
	@GRADLE_USER_HOME="$(GRADLE_USER_HOME_DIR)" ./gradlew -p apps/api ktlintCheck
	@GRADLE_USER_HOME="$(GRADLE_USER_HOME_DIR)" ./gradlew -p apps/worker-media ktlintCheck
	@npm --prefix apps/web run lint

fmt:
	@mkdir -p "$(GRADLE_USER_HOME_DIR)"
	@GRADLE_USER_HOME="$(GRADLE_USER_HOME_DIR)" ./gradlew -p apps/api ktlintFormat
	@GRADLE_USER_HOME="$(GRADLE_USER_HOME_DIR)" ./gradlew -p apps/worker-media ktlintFormat
	@npm --prefix apps/web run fmt

openapi-validate:
	@echo "No OpenAPI validator wired yet (see docs/04-api-spec.md and docs/14-research-plan.md)."
