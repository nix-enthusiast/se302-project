# Clean-PC Installation & Verification Checklist (DEP-01 – DEP-07)

Verification protocol for **AESS v1.0.0** on a clean 64-bit Windows 10/11 machine
with no JDK/JRE, no Maven/IDE, and all network adapters disabled (Design Document
Section 11.5).

## Test Environment

| Field | Value |
|---|---|
| Tester | Emre Taşkın |
| Date | YYYY-MM-DD |
| OS & Architecture | Windows 10 / 11 (64-bit x64) |
| Installer File | `AESS-Setup-1.0.0.exe` |
| Installer Size | _TBD_ |
| Release Commit | _TBD_ |

---

## Verification Steps

| Test ID | Step | Expected Outcome | Requirement | Status | Notes |
|---|---|---|---|---|---|
| **DEP-01** | Confirm clean host (`java -version` fails; network disabled). | No Java runtime exists on host; PC is completely offline. | NFR3 | [ ] Pass / [ ] Fail | |
| **DEP-02** | Copy `AESS-Setup-1.0.0.exe` via USB and run default installation. | Installer finishes without errors or network prompts; creates `C:\Program Files\AESS\` and shortcuts. | NFR2, NFR4 | [ ] Pass / [ ] Fail | |
| **DEP-03** | Launch `AESS.exe` from Start Menu as a standard Windows user. | Main window opens cleanly in English with no console window or missing-DLL errors. | NFR1, NFR2, NFR3 | [ ] Pass / [ ] Fail | |
| **DEP-04** | Open **Help → Help** from the menu bar while offline. | Offline English Help opens and displays input formats, scheduling steps, and timetable views. | FR10, NFR1, NFR3, NFR4 | [ ] Pass / [ ] Fail | |
| **DEP-05** | Import sample classroom and enrollment files, configure a 5-day × 4-slot period, and click **Generate**. After the failure dialog appears, extend to 10 days × 4 slots and retry. | For 5 days, no valid timetable is shown; dialog reports an infeasible period, lists unscheduled exams, and offers period extension. After extending to 10 days, a validated timetable is generated and all four views render accurately. | FR1–FR7, FR12–FR19 | [ ] Pass / [ ] Fail | |
| **DEP-06** | Save timetable locally (`.json`) and export CSV (`.csv`) to `%USERPROFILE%\Documents\`. | Both files write cleanly with no permission errors; CSV contains English headings. | FR8, FR9, NFR1 | [ ] Pass / [ ] Fail | |
| **DEP-07** | Run **Uninstall AESS** from Windows Installed Apps. | Binaries, runtime, Help files, and shortcuts are removed cleanly; user exports in `Documents` remain untouched. | NFR4 | [ ] Pass / [ ] Fail | |

---

## Defect Log

If any test fails, open a **GitHub Issue** using the bug-report template and record the issue number below:

- None recorded yet.