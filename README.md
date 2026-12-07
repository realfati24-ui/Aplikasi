# Jayden Motion Studio Desktop

Windows desktop migration foundation for Jayden Motion Studio v0.3 (dark crimson theme).

## Build automatically with GitHub Actions

1. Create a new GitHub repository, for example `JaydenMotionStudio-Desktop`.
2. Upload the **contents** of this folder to the repository (the `build.gradle.kts`, `settings.gradle.kts`, `src/`, `.github/`, etc. must be at the repository root).
3. Open the repository's **Actions** tab.
4. Select **Build Jayden Motion Studio for Windows**.
5. Click **Run workflow** (or push a commit to `main`).
6. Wait for the workflow to finish, then open the completed run.
7. In **Artifacts**, download `Jayden-Motion-Studio-Windows-EXE`.

The workflow installs JDK 17 and WiX Toolset, then runs `gradle packageExe` on a Windows runner.

## Local build

Requirements: Windows 10/11 64-bit, JDK 17, Gradle 8.10.2, and WiX Toolset.

Run in this folder:

```powershell
gradle packageExe
```

Installer output is expected under:

```text
build/compose/binaries/main/exe/
```

## Project structure

- `src/main/kotlin/` — Compose Desktop application source
- `src/main/resources/assets/` — copied catalog and effect assets from the Android project
- `.github/workflows/windows-exe.yml` — automated Windows EXE build

## Important feature status

This repository is a **desktop UI migration foundation**, not a completed port of the Android editing engine. The desktop window, navigation, dark-red UI, basic editor workspace, and Windows media file picker are included. The current preview and timeline are placeholders; imported files are listed but are not decoded or rendered. Android-specific rendering, full keyframe/graph editor behavior, audio processing, and MP4 export still require desktop implementations.

GitHub Actions has been configured, but an EXE is not produced until the workflow runs successfully.
