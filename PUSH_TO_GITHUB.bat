@echo off
cd /d "%~dp0"
setlocal EnableExtensions EnableDelayedExpansion
title STORE CONTROLL - GitHub Push

echo ==========================================
echo   STORE CONTROLL - Upload to GitHub
echo ==========================================
echo.

where git >nul 2>nul
if errorlevel 1 (
  echo ERROR: Git is not installed or is not in PATH.
  echo Install Git for Windows from https://git-scm.com/download/win
  pause
  exit /b 1
)

git rev-parse --is-inside-work-tree >nul 2>nul
if errorlevel 1 (
  echo Initializing Git repository...
  git init
  if errorlevel 1 goto :error
)

git remote get-url origin >nul 2>nul
if errorlevel 1 (
  echo.
  echo Paste the HTTPS URL of your GitHub repository.
  echo Example: https://github.com/USERNAME/StoreControllAndroid.git
  set "REPO_URL="
  set /p "REPO_URL=GitHub repository URL: "
  if not defined REPO_URL (
    echo No repository URL entered.
    pause
    exit /b 1
  )
  git remote add origin "!REPO_URL!"
  if errorlevel 1 goto :error
) else (
  echo Existing GitHub remote:
  git remote get-url origin
)

echo.
echo Preparing files...
git branch -M main
git add .
if errorlevel 1 goto :error

git diff --cached --quiet
if not errorlevel 1 (
  echo No new changes to commit.
) else (
  git commit -m "Update Store Controll Android project"
  if errorlevel 1 goto :error
)

echo.
echo Pushing project to GitHub...
git push -u origin main
if errorlevel 1 (
  echo.
  echo PUSH FAILED.
  echo Check repository URL, internet connection, and GitHub sign-in.
  echo If prompted, sign in through the browser opened by Git Credential Manager.
  pause
  exit /b 1
)

echo.
echo ==========================================
echo Upload completed successfully.
echo Open GitHub repository, then Actions.
echo GitHub Actions will build the Android APK.
echo ==========================================
pause
exit /b 0

:error
echo.
echo An error occurred. Review the Git error shown above.
pause
exit /b 1
