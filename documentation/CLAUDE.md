# FireBook Documentation Navigation

Quick reference guide for navigating FireBook project documentation.

## 📑 Documentation Files

| File | Purpose | When to Read |
|------|---------|-------------|
| **REQUIREMENTS_EN.md** | Business requirements in English | Understanding what the app does, business rules, user flows |
| **REQUIREMENTS_PT.md** | Business requirements in Portuguese | Portuguese version of requirements |
| **TECHNICAL.md** | Architecture & implementation patterns | Building features, understanding MVVM + Clean Architecture |
| **PROCESS_FLOWS.md** | Business logic flows with diagrams | Understanding process sequences, requirements for flows |
| **ISSUES_TO_FIX.md** | Bugs, improvements, features to implement | Finding work to do, tracking progress |
| **AI_INSTRUCTIONS.md** | AI guidelines for contributing to project | How to contribute code, documentation standards |
| **CLAUDE.md** | This file - navigation index | Finding the right documentation |

## 🎯 By Task Type

### "I need to understand what the app does"
→ Read: **REQUIREMENTS_EN.md**

### "I need to implement a feature"
→ Read: **TECHNICAL.md** (architecture & patterns)  
→ Check: **PROCESS_FLOWS.md** (if flow-related)  
→ Follow: **AI_INSTRUCTIONS.md** (contribution guidelines)  
→ Track in: **ISSUES_TO_FIX.md**

### "I need to fix a bug"
→ Check: **ISSUES_TO_FIX.md** (find the bug)  
→ Read: **TECHNICAL.md** (understand affected components)  
→ Follow: **AI_INSTRUCTIONS.md** (testing, PR, docs)

### "I need to understand a business process"
→ Read: **PROCESS_FLOWS.md** (sequence diagram)  
→ Check: **REQUIREMENTS_EN.md** (business rules)

### "I'm adding a new process flow"
→ Check: **PROCESS_FLOWS.md** (template & examples)  
→ Verify: **REQUIREMENTS_EN.md** (business rules)  
→ Document in: **AI_INSTRUCTIONS.md** checklist

### "I need to know project guidelines"
→ Read: **AI_INSTRUCTIONS.md** (complete guidelines)  
→ Key points:
  - Always open PRs (never commit to develop or main)
  - Feature branch PRs target `develop` (stg); only `develop` → `main` PRs target `main` (prod release)
  - Delete the feature branch after it is merged to `develop`
  - Every screen supports Android, iOS, and the web
  - Each screen has a Screen file, a ViewModel (receives use cases), and a UI state class
  - Write unit tests for every feature
  - Update documentation when business rules change
  - Mark completed features in ISSUES_TO_FIX.md

## 📋 Documentation Status

- ✅ **REQUIREMENTS_EN.md** - Complete business requirements
- ✅ **REQUIREMENTS_PT.md** - Portuguese requirements
- ✅ **TECHNICAL.md** - MVVM + Clean Architecture, all patterns documented
- ✅ **PROCESS_FLOWS.md** - Login, Maintenance Visit, Offline Sync, Reports documented
- ✅ **ISSUES_TO_FIX.md** - Bug tracking and feature planning
- ✅ **AI_INSTRUCTIONS.md** - Complete contribution guidelines

## 🔑 Key Points to Remember

1. **Never commit directly to `develop` or `main`** - Always create a PR
   - Feature branch PRs → `develop` (stg); `develop` → `main` PRs for prod releases only
   - Delete the feature branch after it is merged to `develop`
2. **Write tests** - Unit tests required for all features
3. **Update docs** - When business rules or features change, update relevant files
4. **Mark progress** - Update ISSUES_TO_FIX.md when work is done
5. **Check processes** - Complex flows documented in PROCESS_FLOWS.md
6. **Follow patterns** - MVVM + Clean Architecture as documented in TECHNICAL.md

## ⚙️ Architecture Quick Reference

**Pattern**: MVVM + Clean Architecture  
**UI**: Compose Multiplatform (shared Android/iOS)  
**Layers**:
- Domain: Use Cases (business logic)
- Data: Repositories (network + database)
- Presentation: ViewModels + UI States
- UI: Compose Functions

See **TECHNICAL.md** for details and code examples.

## 🤔 When to Ask the Client

Ask client if you find:
- Ambiguity in business requirements
- Process flow doesn't match stated requirements
- Business rule contradictions
- Unclear acceptance criteria
- Scope questions

Document resolution in **REQUIREMENTS_EN.md** and note in **ISSUES_TO_FIX.md**.

## 📞 Getting Help

1. **Implementation patterns?** → TECHNICAL.md
2. **Process sequence?** → PROCESS_FLOWS.md
3. **Bug/feature to work on?** → ISSUES_TO_FIX.md
4. **Business rules?** → REQUIREMENTS_EN.md
5. **Contribution guidelines?** → AI_INSTRUCTIONS.md
6. **Lost?** → This file (CLAUDE.md)

---

Last updated: 2026-10-07
