# Clean-PC Installation & Verification Checklist (DEP-01 – DEP-07)

Verification protocol for **AESS v1.0.0** on a clean 64-bit Windows 10/11 machine
with no JDK/JRE, no Maven/IDE, and all network adapters disabled (Design Document
Section 11.5).

## Test Environment

Record the candidate hash from the actual installer using Get-FileHash before testing.
The published v1.0.0 installer at f7bf3328 is an earlier artifact. Its results do not certify a rebuild.
Leave results open until the stated clean-machine steps have been performed.

| Field | Value |
|---|---|
| Tester | *(to be filled)* |
| Date | *(to be filled)* |
| OS & Architecture | *(record edition, build and architecture)* |
| Installer File | `AESS-Setup-1.0.0.exe` |
| Installer Size | *(record bytes)* |
| Release Commit | *(record full source revision)* |
| Installer SHA-256 | *(record tested artifact)* |

---

## Verification Steps

| Test ID | Step | Expected Outcome | Requirement | Status | Notes |
|---|---|---|---|---|---|
| **DEP-01** | Confirm clean host (`java -version` fails; network disabled). | No Java runtime exists on host; PC is completely offline. | NFR3 | [ ] Pass / [ ] Fail | *(to be filled)* |
| **DEP-02** | Copy `AESS-Setup-1.0.0.exe` via USB and run default installation. | Installer finishes without errors or network prompts; creates `C:\Program Files\AESS\` and shortcuts. | NFR2, NFR4 | [ ] Pass / [ ] Fail | *(to be filled)* |
| **DEP-03** | Launch `AESS.exe` from Start Menu as a standard Windows user. | Main window opens cleanly in English with no console window or missing-DLL errors. | NFR1, NFR2, NFR3 | [ ] Pass / [ ] Fail | *(to be filled)* |
| **DEP-04** | Open **Help → Help** from the menu bar while offline. | Offline English Help opens and displays input formats, scheduling steps, and timetable views, including the "Opening a saved timetable" section. | FR10, NFR1, NFR3, NFR4 | [ ] Pass / [ ] Fail | *(to be filled)* |
| **DEP-05** | Import the bundled sample classroom and enrollment files. Do **not** manually configure slots — leave the slot settings at their defaults (5 slots per weekday at 09:00, 11:00, 13:00, 15:00, 17:00; 4 slots per weekend day at 10:00, 12:00, 14:00, 16:00). Choose a **Friday** as the period start date and set the length to **5 days** (Fri–Tue → 3 weekdays × 5 + 2 weekend days × 4 = **23 total slots**). Click **Generate**. After the recovery panel appears, extend the period to **10 days** (Fri–Sun → 6 weekdays × 5 + 4 weekend days × 4 = **46 total slots**) and click **Generate** again. | For the 5-day / 23-slot period: no valid timetable is shown; the panel reports an infeasible period, lists unscheduled courses, and offers a period-extension suggestion. For the 10-day / 46-slot period: a validated timetable is generated and all four views (Day, Classroom, Student, Course) render accurately and in sync. | FR1–FR7, FR12–FR19 | [ ] Pass / [ ] Fail | *(to be filled)* |
| **DEP-06** | Save timetable locally (`.json`) and export CSV (`.csv`) to `%USERPROFILE%\Documents\`. | Both files write cleanly with no permission errors; CSV contains English headings. | FR8, FR9, NFR1 | [ ] Pass / [ ] Fail | *(to be filled)* |
| **DEP-07** | Run **Uninstall AESS** from Windows Installed Apps. | Binaries, runtime, Help files, and shortcuts are removed cleanly; user exports in `Documents` remain untouched. | NFR4 | [ ] Pass / [ ] Fail | *(to be filled)* |

---

## Defect Log

- **Virtualized GPU Blank Window (Fixed in v1.0.0):** Initial Sandbox launch showed a blank white JavaFX window under virtual Direct3D (`d3d`). Mitigated by passing `--java-options -Dprism.order=sw` in `installer/build-installer.ps1`.
