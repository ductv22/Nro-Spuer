@echo off
chcp 65001 >nul
title NRO Server - Auto Relaunch
cd /d "E:\D_Clone\may cu\SRC JAVA NRO\Source Teamobi NGON super 17-5\Source Teamobi NGON super"
echo [AutoMaintenance] Dang khoi dong lai server...
echo [AutoMaintenance] Jar: NgocRongOnline.jar
echo [AutoMaintenance] Delay: 5s
"C:\Program Files\Java\jdk-17\bin\java.exe" "-Dfile.encoding=UTF-8" "-Xms1000M" "-Xmx1000M" "-jar" "E:\D_Clone\may cu\SRC JAVA NRO\Source Teamobi NGON super 17-5\Source Teamobi NGON super\dist\NgocRongOnline.jar" "--waitPort=14445" "--waitPortTimeout=180" "--waitPortPollMs=250" "--relaunchDelay=5"
exit /b %ERRORLEVEL%
