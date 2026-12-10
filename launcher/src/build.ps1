# 런처 빌드 → ..\JuruLauncher.exe. 고칠 땐 Launcher.cs 의 VERSION 과 ..\version.txt 를 같이 +1
Set-Location $PSScriptRoot
& C:\Windows\Microsoft.NET\Framework64\v4.0.30319\csc.exe /nologo /codepage:65001 /target:winexe /optimize /out:..\JuruLauncher.exe /r:System.Web.Extensions.dll /r:System.Windows.Forms.dll /r:System.Drawing.dll /r:System.Management.dll /r:System.IO.Compression.dll /r:System.IO.Compression.FileSystem.dll /resource:bg.jpg,bg.jpg /resource:pack.mrpack,pack.mrpack /win32icon:icon.ico Launcher.cs
