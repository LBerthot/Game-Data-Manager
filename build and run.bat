@echo off
chcp 65001 >nul
title Game Data Manager

echo.
echo  ========================================
echo   Game Data Manager
echo  ========================================
echo.
echo   Build et lancement en cours...
echo   Ne fermez pas cette fenetre.
echo.
echo   [Appuyez sur une touche pour commencer]
pause >nul

java -version >nul 2>&1
if errorlevel 1 (
    echo.
    echo   ERREUR: Java non trouve.
    echo   Installez Java 21+ depuis https://adoptium.net/
    echo.
    pause
    exit
)

echo.
echo   ========================================
echo   BUILD MAVEN EN COURS
echo   ========================================
echo.

call mvn package -DskipTests

echo.
echo   ========================================
echo   BUILD TERMINE - Code: %errorlevel%
echo   ========================================
echo.

if errorlevel 1 (
    echo   ERREUR detectee lors du build.
    echo.
    pause
    exit
)

if not exist "target\game-data-manager-1.0.0.jar" (
    echo   ERREUR: JAR non trouve apres build.
    echo.
    pause
    exit
)

echo   Lancement de l'application...
echo.

java --enable-preview -jar "target\game-data-manager-1.0.0.jar"

echo.
echo   ========================================
echo   APPLICATION FERMEE
echo   ========================================
echo.
pause
