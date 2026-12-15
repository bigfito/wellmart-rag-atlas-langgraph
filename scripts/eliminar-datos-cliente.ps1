[CmdletBinding()]
param(
    [string]$ClienteId,
    [string]$Confirmar
)

# RF-33: sin -Confirmar solo cuenta; con -Confirmar exige repetir el mismo cliente.
if ($ClienteId -notmatch '^[1-9][0-9]*$') {
    Write-Host "Cliente inválido: se requiere un entero positivo."
    exit 1
}
$numeroCliente = [System.Numerics.BigInteger]::Parse($ClienteId)
if ($numeroCliente -gt [System.Numerics.BigInteger]::Parse("9223372036854775807")) {
    Write-Host "Cliente inválido: excede el máximo de un entero de 64 bits."
    exit 1
}
if ($PSBoundParameters.ContainsKey("Confirmar") -and $Confirmar -cne $ClienteId) {
    Write-Host "Confirmación inválida: debe repetir el mismo número de cliente."
    exit 1
}

$ErrorActionPreference = "Stop"
$docker = Join-Path $env:LOCALAPPDATA "Programs\DockerDesktop\resources\bin\docker.exe"
$raiz = Split-Path -Parent $PSScriptRoot
$confirmacion = if ($PSBoundParameters.ContainsKey("Confirmar")) { "1" } else { "0" }

function Nativo([string]$nombre, [string[]]$argumentos) {
    $preferenciaAnterior = $ErrorActionPreference
    $ErrorActionPreference = "Continue"
    $salida = @(& $docker @argumentos 2>&1)
    $codigo = $LASTEXITCODE
    $ErrorActionPreference = $preferenciaAnterior
    $texto = ($salida | ForEach-Object { $_.ToString() }) -join [Environment]::NewLine
    if ($codigo -ne 0) {
        $mensaje = $texto -replace '\s+', ' '
        throw "$nombre terminó con código $codigo. $mensaje"
    }
    return $texto.Trim()
}

if (-not (Test-Path $docker)) {
    Write-Host "No se encontró Docker Desktop."
    exit 1
}

Push-Location $raiz
$tempId = [guid]::NewGuid().ToString("N")
$temp = "/tmp/wellmart-rf33-$tempId"
try {
    try {
        [void](Nativo "Preparar archivos" @("compose", "exec", "-T", "-u", "root", "mongod", "mkdir", "-p", $temp))
        [void](Nativo "Copiar consultas" @("compose", "cp", "data-models/mongodb-model/05-consultas-memoria.js", "mongod:${temp}/05-consultas-memoria.js"))
        [void](Nativo "Copiar comando" @("compose", "cp", "data-models/mongodb-model/10-eliminar-datos-cliente.js", "mongod:${temp}/10-eliminar-datos-cliente.js"))

        $comando = 'cd ' + $temp + ' && mongosh --quiet -u "$MONGO_ROOT_USERNAME" -p "$MONGO_ROOT_PASSWORD" --authenticationDatabase admin 10-eliminar-datos-cliente.js'
        $salida = Nativo "Eliminación de datos" @(
            "compose", "exec", "-T",
            "-e", "WELLMART_CLIENTE_ID=$ClienteId",
            "-e", "WELLMART_CONFIRMAR=$confirmacion",
            "mongod", "sh", "-c", $comando
        )
        $coincidencia = [regex]::Match($salida, 'RESULTADO_RF33=(\{[^\r\n]*\})')
        if (-not $coincidencia.Success) { throw "MongoDB no devolvió el resultado esperado." }
        $resultado = $coincidencia.Groups[1].Value | ConvertFrom-Json
        if ([string]$resultado.cliente -cne $ClienteId) { throw "El resultado no corresponde al cliente solicitado." }

        Write-Host "Cliente $($resultado.cliente) | modo: $($resultado.modo) | memorias: $($resultado.memorias) | conversaciones: $($resultado.conversaciones) | eventos: $($resultado.eventos) | ejecuciones: $($resultado.ejecuciones)"
    } finally {
        [void](Nativo "Limpiar archivos temporales" @("compose", "exec", "-T", "-u", "root", "mongod", "sh", "-c", "rm -rf $temp"))
    }
} catch {
    $mensaje = $_.Exception.Message -replace '\s+', ' '
    Write-Host "No se pudo completar la operación para el cliente $ClienteId. $mensaje"
    exit 1
} finally {
    Pop-Location
}
exit 0
