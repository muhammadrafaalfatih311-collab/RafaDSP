@echo off
setlocal
cd /d "%~dp0"

where git >nul 2>nul
if errorlevel 1 (
  echo Error: Git is not installed or not on PATH. 1>&2
  exit /b 1
)
git rev-parse --is-inside-work-tree >nul 2>nul
if errorlevel 1 git init -b main
if errorlevel 1 exit /b 1

where gh >nul 2>nul
if errorlevel 1 goto :manual
gh auth status >nul 2>nul
if errorlevel 1 goto :manual

for /f "delims=" %%U in ('gh api user -q .login') do set "GH_USER=%%U"
if not defined GH_USER (
  echo Error: Could not determine the authenticated GitHub username. 1>&2
  exit /b 1
)

set "REPO_NAME=rafa-audio-dsp"
set /p "REPO_NAME=Repository name [rafa-audio-dsp]: "
if not defined REPO_NAME set "REPO_NAME=rafa-audio-dsp"
set "VISIBILITY=private"
set /p "VISIBILITY=Visibility (public/private) [private]: "
if not defined VISIBILITY set "VISIBILITY=private"
if /i "%VISIBILITY%"=="public" (
  set "VISIBILITY_FLAG=--public"
) else if /i "%VISIBILITY%"=="private" (
  set "VISIBILITY_FLAG=--private"
) else (
  echo Visibility must be public or private. 1>&2
  exit /b 1
)

powershell -NoProfile -ExecutionPolicy Bypass -Command "$p='README.md'; $t=[IO.File]::ReadAllText($p); $t=$t.Replace('<GITHUB_USER>',$env:GH_USER).Replace('<REPO_NAME>',$env:REPO_NAME); [IO.File]::WriteAllText($p,$t)"
if errorlevel 1 exit /b 1
git add .
git rev-parse --verify HEAD >nul 2>nul
if errorlevel 1 (
  git commit -m "Initial commit: RAFA AUDIO DSP"
) else (
  git diff --cached --quiet
  if errorlevel 1 git commit -m "Initial commit: RAFA AUDIO DSP"
)
if errorlevel 1 exit /b 1
gh repo create "%REPO_NAME%" %VISIBILITY_FLAG% --source=. --remote=origin --push
exit /b %ERRORLEVEL%

:manual
git add .
git rev-parse --verify HEAD >nul 2>nul
if errorlevel 1 (
  git commit -m "Initial commit: RAFA AUDIO DSP"
) else (
  git diff --cached --quiet
  if errorlevel 1 git commit -m "Initial commit: RAFA AUDIO DSP"
)
if errorlevel 1 exit /b 1
echo GitHub CLI (gh) is missing or not authenticated; local Git is ready.
echo Create a GitHub repository, then run:
echo   git remote add origin ^<URL^>
echo   git add . ^&^& git commit -m "Initial commit: RAFA AUDIO DSP"
echo   git push -u origin main
exit /b 0
