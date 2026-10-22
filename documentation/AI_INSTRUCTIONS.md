# AI Instructions for FireBook Project

## Overview

This document defines how AI assistants should work on the FireBook project. All AI contributions must follow these guidelines to maintain code quality, proper documentation, and project consistency.

## Core Principles

### 1. Version Control & PR Workflow

**Rule: NEVER commit directly to the `develop` or `main` branches**

Branches and environments:

| Branch | Purpose | Deploys to |
|--------|---------|------------|
| `feature/*`, `bugfix/*`, `improvement/*` | Work in progress | — |
| `develop` | Integration branch | stg |
| `main` | Production releases | prod |

PR targets:

- PRs from feature branches (`feature/*`, `bugfix/*`, `improvement/*`) **always target `develop`**, never `main`
- PRs to `main` are opened **only from `develop`**, and only for prod release versions

All changes must follow this workflow:

1. Create a feature branch from `develop` with a descriptive name:
   - Feature: `feature/create-maintenance-visit`
   - Bug fix: `bugfix/qr-code-scanning-issue`
   - Improvement: `improvement/optimize-database-queries`

2. Make changes and commit to the feature branch

3. **ALWAYS open a Pull Request** before merging to `develop`
   - PR title should be clear and descriptive
   - PR description should reference any related issues
   - Include what was changed and why

4. Wait for review before merging

5. After PR approval, merge to `develop` (deploys to stg)

6. **ALWAYS delete the feature branch after it is merged to `develop`** (both the remote and local branch)

7. For a prod release, open a PR from `develop` to `main`

### 2. Testing Requirements

**Rule: Every development must include unit tests**

- New features must have corresponding unit tests
- Bug fixes must include tests that verify the fix
- Tests should cover:
  - Happy path scenarios
  - Edge cases
  - Error conditions
  - Domain layer logic (Use Cases)
  - Presentation layer logic (ViewModels)

- Test coverage should be meaningful, not just for coverage percentage
- Tests must pass locally before opening a PR

### 3. Documentation Updates

**Rule: Documentation must be updated with every change**

**When to update documentation:**

- **New Feature**: Add to REQUIREMENTS_EN.md if it's a business requirement, or to TECHNICAL.md if it's a technical implementation detail
- **Business Rule Change**: Update REQUIREMENTS_EN.md immediately and mark in ISSUES_TO_FIX.md what was changed
- **Process Flow Change**: Update PROCESS_FLOWS.md with new/updated sequence diagrams and flow descriptions
- **API/Contract Changes**: Update TECHNICAL.md with new endpoints, repository interfaces, or use case signatures
- **Architecture Decision**: Document in TECHNICAL.md with rationale

**Documentation Files:**
- `REQUIREMENTS_EN.md` - Business requirements only
- `REQUIREMENTS_PT.md` - Portuguese version of requirements
- `TECHNICAL.md` - Architecture decisions, patterns, and implementation guidance
- `PROCESS_FLOWS.md` - Business logic flows with sequence diagrams
- `ISSUES_TO_FIX.md` - Known bugs, improvements, and future work
- `CLAUDE.md` - Navigation index

### 4. Feature Completion Tracking

**Rule: Mark features as done in ISSUES_TO_FIX.md**

When a feature is implemented and ready:
1. Move from "In Progress" or "Planned" to "Completed" section in ISSUES_TO_FIX.md
2. Include completion date
3. Note if there are any related items (tests, documentation, etc.)

Example:
```markdown
## Completed Features

### Login Flow Implementation (2026-10-07)
- Authentication with email/password
- Token refresh mechanism
- Session management
- Tests: 95% coverage
- Documentation: Added to PROCESS_FLOWS.md
```

### 5. Business Rule Changes

**Rule: Update documentation when business rules change**

If during implementation you discover that business rules need clarification or have changed:

1. **Update REQUIREMENTS_EN.md** with the corrected business logic
2. **Document in ISSUES_TO_FIX.md** what changed and why (reference as "Business Rule Update")
3. **Update PROCESS_FLOWS.md** if the flow sequence was affected
4. **Update TECHNICAL.md** if technical implementation needs adjustment
5. Include this in the PR description for visibility

### 6. Code Organization Best Practices

Follow the architecture guidelines from TECHNICAL.md:

- **Domain Layer**: Use cases with single responsibility principle
- **Data Layer**: Repositories implementing domain interfaces, with online/offline fallback
- **Presentation Layer**: ViewModels emitting UI States via StateFlow
- **UI Layer**: Compose Multiplatform with 1:1 ViewModel-to-View relationship. Each screen has a Screen file, a ViewModel that receives use cases, and a UI state class
- **UI States**: Separate files from ViewModels, immutable data classes
- **Dependency Injection**: Use Koin modules, organized by layer

### 7. Commit Message Guidelines

Write clear, descriptive commit messages:

```
feat: Add QR code scanning to maintenance visit creation

- Implement QR scanner integration
- Add validation for scanned codes
- Update MaintenanceViewModel to handle scan results
- Add unit tests for scan validation
- Documentation: Updated PROCESS_FLOWS.md with scan flow

Closes #123
```

Format: `<type>: <subject>`

Types:
- `feat`: New feature
- `fix`: Bug fix
- `refactor`: Code refactoring
- `test`: Test additions
- `docs`: Documentation updates
- `chore`: Build, dependency updates, etc.

### 8. AI Responsibilities Checklist

Before opening a PR, verify:

- [ ] Code follows MVVM + Clean Architecture patterns from TECHNICAL.md
- [ ] Every new or changed screen works on Android, iOS, and the web (see TECHNICAL.md, Platform Strategy)
- [ ] Each screen has `<Name>Screen.kt`, `<Name>ViewModel.kt` (receives use cases only), and `<Name>UiState.kt` (see TECHNICAL.md, Presentation Layer)
- [ ] Server database queries use Exposed, with no SQL strings or raw JDBC statements in application code (see TECHNICAL.md, SQL database)
- [ ] Unit tests are written and passing
- [ ] All new public functions/classes have documentation
- [ ] REQUIREMENTS_EN.md updated if business logic changed
- [ ] PROCESS_FLOWS.md updated if workflow sequence changed
- [ ] TECHNICAL.md updated if architecture/patterns changed
- [ ] ISSUES_TO_FIX.md updated (mark completed items, note changes)
- [ ] No direct commits to `develop` or `main` branches
- [ ] Feature branch created from latest `develop`
- [ ] PR targets `develop` (only `develop` → `main` PRs target `main`)
- [ ] PR title and description are clear

## Documentation Reference

### When to Consult Each File

| You need to... | Consult... |
|---|---|
| Understand what the app does | REQUIREMENTS_EN.md |
| Find technical documentation | TECHNICAL.md |
| Find navigation/quick reference | CLAUDE.md |
| See business process flows | PROCESS_FLOWS.md |
| Track bugs and improvements | ISSUES_TO_FIX.md |
| Need Portuguese requirements | REQUIREMENTS_PT.md |

### File Purposes

- **CLAUDE.md**: Navigation index. Points to correct file based on task.
- **REQUIREMENTS_EN.md**: Business requirements only. No technical details.
- **REQUIREMENTS_PT.md**: Portuguese version of business requirements.
- **TECHNICAL.md**: Architecture, design patterns, folder structure, code examples.
- **PROCESS_FLOWS.md**: Business logic flows with sequence diagrams and descriptions.
- **ISSUES_TO_FIX.md**: Bugs, improvements, and planned features with status.
- **AI_INSTRUCTIONS.md**: This file. Guidelines for AI work on the project.

## Important Notes

- **Platform Strategy**: Android, iOS, and the web are developed in parallel using Compose Multiplatform for 100% UI code sharing. Every screen must support all three. This is not future work.
- **Repository Pattern**: Online-first with offline fallback to local database, sync pending changes later.
- **Idempotency**: All operations must be idempotent for reliable sync and retry logic.
- **State Management**: All UI state changes must go through ViewModels with immutable state objects.

## Questions or Clarifications

If during development there's uncertainty about:
- Business logic interpretation → Check REQUIREMENTS_EN.md and ask the client
- Technical implementation → Check TECHNICAL.md
- Process sequences → Check PROCESS_FLOWS.md
- Known issues affecting work → Check ISSUES_TO_FIX.md

Always prioritize asking the client over making assumptions about business logic.
