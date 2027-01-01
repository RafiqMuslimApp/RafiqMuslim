# Windows: powershell -ExecutionPolicy Bypass -File get_audio.ps1
# يتحقق من ملفي الأذان ويكمل النسخة الناقصة من الأخرى (لا يحتاج إنترنت).
$ErrorActionPreference="Stop"; Set-Location $PSScriptRoot
$raw="app\src\main\res\raw"; $web="app\src\main\assets\www\audio"
New-Item -ItemType Directory -Force $raw,$web | Out-Null
foreach($f in "adhan_fajr.mp3","adhan_regular.mp3","dua_wasila.mp3"){
  if(-not (Test-Path "$raw\$f") -and (Test-Path "$web\$f")){ Copy-Item "$web\$f" "$raw\$f" }
  if(-not (Test-Path "$web\$f") -and (Test-Path "$raw\$f")){ Copy-Item "$raw\$f" "$web\$f" }
  if(-not (Test-Path "$raw\$f") -or -not (Test-Path "$web\$f")){ throw "ناقص: $f - ضعه في $raw وفي $web" }
  if((Get-Item "$raw\$f").Length -lt 20000){ throw "$f فاسد" }
}
"ملفات الصوت (الأذان + دعاء الوسيلة) موجودة وسليمة."
