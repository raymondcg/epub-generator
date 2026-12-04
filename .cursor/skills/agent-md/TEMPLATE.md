# AGENTS.md - Codebase Context for AI AGENTS

**NOTE FOR FUTURE AI AGENTS:**
- Read this file FIRST before starting any new task
- Use this context to write accurate task prompts, execution plans, and milestones
- Update this file after your task completes (incremental updates only for relevant changes)

## Last Updated
- **Date**: [Current UTC timestamp in ISO8601 format, e.g., 2025-11-04T10:30:00Z]
- **Task**: [Task name from implementation]
- **Developer**: [Developer name or "AI Agent"]

## Description
[2-3 sentences describing the overall purpose and primary capabilities of this repo]
**Do NOT** repeat content covered by other sections.

## Technology Stack
[List core technologies used in this repo. Include dependency management parent name and version (if applicable)]

## Project structure
[Tree structure showing all package/module, resource, and other directories with one-line purpose (do not include individual files)]
**Do NOT** include individual files

## Dependency Files
**Examples:**
- **Python**: requirements.txt, pyproject.toml, Pipfile
- **Node.js**: package.json
- **Java**: pom.xml, build.gradle

## Local Development Setup

**Prerequisites:** [List required tools and versions]

**Environment Setup:** [Required environment variables and configurations]

**Setup Commands:**

Document the actual commands for **this** repo, derived from its dependency manifest and any existing Makefile, Taskfile, CI config, or CONTRIBUTING.md. Cover, in order:

1. **Install dependencies**
2. **Build** (build goal, not install/publish — e.g. `mvn package`)
3. **Run tests with coverage** (only if already configured)
4. **Run migrations**, if applicable
5. **Start the application**

Do not invent commands. Omit steps that do not apply.

**Verification:**
- Health/smoke checks and how to run tests

**Common Issues:**
- Frequent local failures and fixes

## Development workflow
[branching strategy, PR process, commit conventions, CI/CD approach]
