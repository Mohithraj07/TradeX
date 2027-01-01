# TradeX Learning Academy — Content Inventory

Source of truth: `backend/src/main/resources/learning/curriculum_v1.json` (version 2, updated `2027-01-01`).

## Current Verified Counts (v2)
- **Tracks:** 20 (`CORE`: 15, `SPECIAL`: 5)
- **Modules (grouped):** 49
- **Lessons:** 76 (`BEGINNER`: 32, `INTERMEDIATE`: 34, `ADVANCED`: 10)
- **Quiz Questions:** 168 (`MCQ`: 117, `NUMERICAL`: 33, `MULTI_SELECT`: 8, `SCENARIO`: 10)
- **Source References:** 157 across 12 unique verified official URLs

*(Historical v1 baseline on 2026-12-27 had 152 questions and 156 sources prior to the content quality & tax fixes.)*

## Per-Lesson Mandatory Schema Verified
Every single one of the 76 lessons contains:
1. Title, slug, module group, difficulty, duration (min), prerequisites.
2. Summary & Introduction.
3. ≥ 2 Learning Objectives.
4. Detailed original Markdown explanation (`explanationMd`, all ≥ 200 chars).
5. Key Terminology array (`term` + `definition`).
6. Worked hypothetical ₹ example (`examplesMd`).
7. Formulas with variable explanations where applicable (`formulasMd`).
8. Common Mistakes & Risk Warnings.
9. Practical TradeX Simulator Exercise + deep-link route (`relatedFeature`, `relatedRoute`).
10. ≥ 2 Official Source References with authority, title, URL, and access date.
11. ≥ 2 Quiz Questions with answer & explanation (never sent to client before submission).
12. Explicit `effectiveDate` (`2026-04-01`) on Indian taxation & STT lessons.
