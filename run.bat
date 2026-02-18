@echo off
chcp 65001 >nul

java -version >nul 2>&1
if errorlevel 1 (
    msg * "Java 21+ est requis. Installez-le depuis https://adoptium.net/"
    exit
)

if not exist "target\game-data-manager-1.0.0.jar" (
    msg * "Application non disponible. Lancez build.bat d'abord."
    exit
)

start "" java --enable-preview -jar "target\game-data-manager-1.0.0.jar"
