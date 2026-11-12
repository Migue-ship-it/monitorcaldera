@echo off
title SERVIDOR JAVA ADSO
cd /d "C:\ProyectosADSO"

echo [-] Compilando MonitorIndustrial.java...
"C:\Program Files\Eclipse Adoptium\jdk-25.0.5.8-hotspot\bin\javac.exe" -encoding UTF-8 MonitorIndustrial.java

if %errorlevel% neq 0 (
    echo [!] Error de compilacion. Revisa tu codigo en Notepad++.
    pause
    exit
)

echo [+] Compilacion exitosa. Abriendo navegador...
start http://localhost:8080

echo [-] Iniciando servidor web (Cierra esta ventana para apagarlo)...
"C:\Program Files\Eclipse Adoptium\jdk-25.0.5.8-hotspot\bin\java.exe" MonitorIndustrial
pause
