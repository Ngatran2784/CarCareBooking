@echo off
setlocal
REM Dat TOMCAT_HOME toi thu muc Apache Tomcat 10.1 va them Maven vao PATH.
REM JDK 17, SQL Server 2022 va database carcare_db da duoc khoi tao.
if not defined TOMCAT_HOME set "TOMCAT_HOME=%CATALINA_HOME%"
if not exist "%TOMCAT_HOME%\bin\catalina.bat" (
    echo [LOI] Dat TOMCAT_HOME toi thu muc Apache Tomcat 10.1.
    exit /b 1
)
set "CATALINA_HOME=%TOMCAT_HOME%"
if not defined CATALINA_BASE set "CATALINA_BASE=%TOMCAT_HOME%"
if not defined CARCARE_HTTP_PORT set "CARCARE_HTTP_PORT=8080"
if not exist "%CATALINA_BASE%\webapps\" (
    echo [LOI] Khong tim thay thu muc webapps trong CATALINA_BASE.
    exit /b 1
)
powershell -NoProfile -Command "$port = 0; if (-not [int]::TryParse($env:CARCARE_HTTP_PORT, [ref]$port) -or $port -lt 1 -or $port -gt 65535) { exit 2 }; if (Get-NetTCPConnection -LocalPort $port -State Listen -ErrorAction SilentlyContinue) { exit 1 }"
if errorlevel 1 (
    echo [LOI] Cong HTTP khong hop le hoac dang duoc su dung.
    exit /b 1
)
if not defined DB_HOST set "DB_HOST=127.0.0.1"
if not defined DB_PORT set "DB_PORT=1433"
if not defined DB_NAME set "DB_NAME=carcare_db"
REM WAR khong chua db.properties: mac dinh Windows Authentication, trustServerCertificate chi cho may phat trien
if not defined DB_URL set "DB_URL=jdbc:sqlserver://%DB_HOST%:%DB_PORT%;databaseName=%DB_NAME%;encrypt=true;trustServerCertificate=true;integratedSecurity=true"
if not defined JDBC_AUTH_DIR set "JDBC_AUTH_DIR=%LOCALAPPDATA%\CarCareBooking\jdbc"
if exist "%JDBC_AUTH_DIR%\mssql-jdbc_auth-12.10.2.x64.dll" set "PATH=%JDBC_AUTH_DIR%;%PATH%"
set "CATALINA_OPTS=%CATALINA_OPTS% -Dfile.encoding=UTF-8"

echo [1/2] Dong goi WAR...
pushd "%~dp0.."
call mvn -q -B package -DskipTests
if errorlevel 1 (
    popd
    exit /b 1
)
copy /y "target\carcare.war" "%CATALINA_BASE%\webapps\carcare.war" >nul
if errorlevel 1 (
    popd
    exit /b 1
)
popd

echo [2/2] CarCareBooking - http://localhost:%CARCARE_HTTP_PORT%/carcare/
call "%CATALINA_HOME%\bin\catalina.bat" run
