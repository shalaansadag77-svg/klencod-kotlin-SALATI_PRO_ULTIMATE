@rem Gradle startup script for Windows (Salati Pro)
@echo off
setlocal
set DIRNAME=%~dp0
set CLASSPATH=%DIRNAME%gradle\wrapper\gradle-wrapper.jar
if not exist "%CLASSPATH%" (
    where gradle >nul 2>nul
    if %errorlevel%==0 (
        gradle %*
        exit /b %errorlevel%
    )
    echo ERROR: gradle-wrapper.jar not found. Open in Android Studio or run 'gradle wrapper'.
    exit /b 1
)
java -classpath "%CLASSPATH%" org.gradle.wrapper.GradleWrapperMain %*
endlocal
