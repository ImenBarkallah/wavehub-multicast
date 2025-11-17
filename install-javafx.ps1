# Script d'installation automatique de JavaFX SDK 22
# Exécutez ce script en tant qu'administrateur si nécessaire

Write-Host "========================================" -ForegroundColor Cyan
Write-Host "Installation de JavaFX SDK 22" -ForegroundColor Cyan
Write-Host "========================================" -ForegroundColor Cyan
Write-Host ""

$javafxVersion = "22"
$downloadUrl = "https://download2.gluonhq.com/openjfx/$javafxVersion/openjfx-${javafxVersion}_windows-x64_bin-sdk.zip"
$installPath = "C:\javafx-sdk-22"
$zipPath = "$env:TEMP\javafx-sdk-22.zip"

Write-Host "Téléchargement de JavaFX SDK 22..." -ForegroundColor Cyan

# Vérifier si JavaFX est déjà installé
if (Test-Path "$installPath\lib\javafx.graphics.jar") {
    Write-Host "JavaFX SDK 22 est déjà installé à $installPath" -ForegroundColor Green
    Write-Host "Fichiers trouvés :" -ForegroundColor Green
    Get-ChildItem -Path "$installPath\lib" -Filter "javafx*.jar" | Select-Object Name
    exit 0
}

Write-Host "JavaFX SDK 22 n'est pas installé." -ForegroundColor Yellow
Write-Host "Téléchargement en cours..." -ForegroundColor Yellow
Write-Host "URL: $downloadUrl" -ForegroundColor Gray
Write-Host ""

try {
    # Télécharger JavaFX
    Invoke-WebRequest -Uri $downloadUrl -OutFile $zipPath -UseBasicParsing
    Write-Host "Téléchargement terminé !" -ForegroundColor Green
    Write-Host ""
    
    # Créer le dossier d'installation
    if (-not (Test-Path $installPath)) {
        New-Item -ItemType Directory -Path $installPath -Force | Out-Null
        Write-Host "Dossier créé : $installPath" -ForegroundColor Green
    }
    
    # Extraire le ZIP dans un dossier temporaire
    Write-Host "Extraction en cours..." -ForegroundColor Yellow
    $tempExtractPath = "$env:TEMP\javafx-extract-temp"
    if (Test-Path $tempExtractPath) {
        Remove-Item $tempExtractPath -Recurse -Force
    }
    Expand-Archive -Path $zipPath -DestinationPath $tempExtractPath -Force
    
    # Déplacer les fichiers si le ZIP contient un sous-dossier
    if (Test-Path "$tempExtractPath\javafx-sdk-22") {
        Write-Host "Réorganisation de la structure..." -ForegroundColor Yellow
        Move-Item -Path "$tempExtractPath\javafx-sdk-22\*" -Destination $installPath -Force
        Remove-Item "$tempExtractPath" -Recurse -Force
    } else {
        Move-Item -Path "$tempExtractPath\*" -Destination $installPath -Force
        Remove-Item $tempExtractPath -Force
    }
    Write-Host "Extraction terminée !" -ForegroundColor Green
    Write-Host ""
    
    # Vérifier l'installation
    if (Test-Path "$installPath\lib\javafx.graphics.jar") {
        Write-Host "========================================" -ForegroundColor Green
        Write-Host "Installation réussie !" -ForegroundColor Green
        Write-Host "========================================" -ForegroundColor Green
        Write-Host ""
        Write-Host "Fichiers installés dans : $installPath\lib\" -ForegroundColor Cyan
        Write-Host ""
        Write-Host "Fichiers JavaFX trouvés :" -ForegroundColor Cyan
        Get-ChildItem -Path "$installPath\lib" -Filter "javafx*.jar" | Select-Object Name | Format-Table -AutoSize
        Write-Host ""
        Write-Host "Prochaines étapes :" -ForegroundColor Yellow
        Write-Host "1. Dans Eclipse, rafraîchissez le projet (F5)" -ForegroundColor White
        Write-Host "2. Si l'erreur persiste, suivez les instructions dans INSTALLER_JAVAFX.md" -ForegroundColor White
    } else {
        Write-Host "ERREUR : L'extraction a échoué. Structure du dossier :" -ForegroundColor Red
        Get-ChildItem -Path $installPath -Recurse -Directory | Select-Object FullName | Format-Table -AutoSize
    }
    
    # Nettoyer le fichier ZIP temporaire
    if (Test-Path $zipPath) {
        Remove-Item $zipPath -Force
        Write-Host "Fichier temporaire supprimé." -ForegroundColor Gray
    }
    
} catch {
    Write-Host "========================================" -ForegroundColor Red
    Write-Host "ERREUR lors de l'installation" -ForegroundColor Red
    Write-Host "========================================" -ForegroundColor Red
    Write-Host $_.Exception.Message -ForegroundColor Red
    Write-Host ""
    Write-Host "Installation manuelle requise :" -ForegroundColor Yellow
    Write-Host "1. Téléchargez JavaFX depuis : https://openjfx.io/" -ForegroundColor White
    Write-Host "2. Extrayez dans : $installPath" -ForegroundColor White
}

