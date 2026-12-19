# Clean-PC Installation & Verification Checklist (DEP-01 – DEP-07)

Verification protocol for **AESS v1.0.0** on a clean 64-bit Windows 10/11 machine
with no JDK/JRE, no Maven/IDE, and all network adapters disabled (Design Document
Section 11.5).

## Test Environment

| Field | Value                                |
|---|--------------------------------------|
| Tester | Emre Taşkın                          |
| Date | 2026-12-19                           |
| OS & Architecture | Windows 11 Pro (64-bit x64) — Offline Windows Sandbox |
| Installer File | `AESS-Setup-1.0.0.exe`               |
| Installer Size | 58.64 MB                             |
| Release Commit | `a42cf24`                                 |

---

## Verification Steps

| Test ID | Step | Expected Outcome | Requirement | Status | Notes |
|---|---|---|---|---|---|
| **DEP-01** | Confirm clean host (`java -version` fails; network disabled). | No Java runtime exists on host; PC is completely offline. | NFR3 | [x] Pass / [ ] Fail | Verified in offline Windows Sandbox (`Networking: Disable`); `java -version` not recognized. |
| **DEP-02** | Copy `AESS-Setup-1.0.0.exe` via USB and run default installation. | Installer finishes without errors or network prompts; creates `C:\Program Files\AESS\` and shortcuts. | NFR2, NFR4 | [x] Pass / [ ] Fail | Default installation succeeded offline; files and shortcuts created cleanly. |
| **DEP-03** | Launch `AESS.exe` from Start Menu as a standard Windows user. | Main window opens cleanly in English with no console window or missing-DLL errors. | NFR1, NFR2, NFR3 | [x] Pass / [ ] Fail | Software rendering (`-Dprism.order=sw`) added to `jpackage` launcher options to prevent blank screen on virtualized GPUs; launches cleanly. |
| **DEP-04** | Open **Help → Help** from the menu bar while offline. | Offline English Help opens and displays input formats, scheduling steps, and timetable views. | FR10, NFR1, NFR3, NFR4 | [x] Pass / [ ] Fail | Offline HTML Help loaded cleanly inside WebView with zero network access. |
| **DEP-05** | Import sample classroom and enrollment files, configure a 5-day × 4-slot period, and click **Generate**. After the failure dialog appears, extend to 10 days × 4 slots and retry. | For 5 days, no valid timetable is shown; dialog reports an infeasible period, lists unscheduled exams, and offers period extension. After extending to 10 days, a validated timetable is generated and all four views render accurately. | FR1–FR7, FR12–FR19 | [x] Pass / [ ] Fail | 5-day infeasible dialog and 10-day valid timetable with all four views verified. |
| **DEP-06** | Save timetable locally (`.json`) and export CSV (`.csv`) to `%USERPROFILE%\Documents\`. | Both files write cleanly with no permission errors; CSV contains English headings. | FR8, FR9, NFR1 | [x] Pass / [ ] Fail | Both files created in `Documents` with no permission errors and English CSV headers. |
| **DEP-07** | Run **Uninstall AESS** from Windows Installed Apps. | Binaries, runtime, Help files, and shortcuts are removed cleanly; user exports in `Documents` remain untouched. | NFR4 | [x] Pass / [ ] Fail | Application folder and shortcuts removed; saved files in `Documents` preserved. |

---

## Defect Log

- **Virtualized GPU Blank Window (Fixed):** Initial Sandbox launch showed a blank white JavaFX window under virtual Direct3D (`d3d`). Resolved permanently by passing `--java-options -Dprism.order=sw` in `installer/build-installer.ps1` and re-verifying clean launch.