@echo off
rem Sube build\windows a Epic con BuildPatchTool. Los identificadores estan en el Portal de desarrolladores > Artifacts and Binaries.
rem El secreto del cliente se lee de la variable de entorno EPIC_CLIENT_SECRET (no lo escribas en este archivo).
set ORG=TU_ORGANIZATION_ID
set PRODUCT=TU_PRODUCT_ID
set ARTIFACT=TU_ARTIFACT_ID
set CLIENT=TU_CLIENT_ID
BuildPatchTool.exe -OrganizationId="%ORG%" -ProductId="%PRODUCT%" -ArtifactId="%ARTIFACT%" -ClientId="%CLIENT%" -ClientSecretEnvVar="EPIC_CLIENT_SECRET" -mode=UploadBinary -BuildRoot="..\..\build\windows" -CloudDir="..\..\build\epic_cloud" -BuildVersion="1.0.0" -AppLaunch="Estirpe.exe" -AppArgs=""
