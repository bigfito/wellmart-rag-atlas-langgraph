#Requires -Version 5.1
param([ValidatePattern('^(0|[6-9][.][0-9]{2})$')][string]$LimiteRF41 = '0',
      [switch]$Demo,
      [switch]$Repeticion)
# Ejecutar con powershell.exe -NoProfile -File (Windows PowerShell).
Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'
if ($PSVersionTable.PSEdition -ne 'Desktop') {
    throw 'Usa powershell.exe -NoProfile -File .\langgraph\terraform\sesion.ps1'
}
$principal = [Security.Principal.WindowsPrincipal]::new([Security.Principal.WindowsIdentity]::GetCurrent())
if ($principal.IsInRole([Security.Principal.WindowsBuiltInRole]::Administrator)) {
    throw 'Usa una consola normal, sin elevar.'
}

# El canal recibe nombres de operaciones. No hay una operacion de lectura de credenciales.
$acl = [IO.Pipes.PipeSecurity]::new()
$acl.SetAccessRuleProtection($true,$false)
$network = [Security.Principal.SecurityIdentifier]::new('S-1-5-2')
$acl.AddAccessRule([IO.Pipes.PipeAccessRule]::new($network,'FullControl','Deny'))
$acl.AddAccessRule([IO.Pipes.PipeAccessRule]::new($principal.Identity.User,'FullControl','Allow'))
$canal = 'wellmart-ola10-terraform-v1'
if ($Repeticion) {
    if ($LimiteRF41 -cne '6.73' -or !$Demo) { throw 'Revisar saldo de la repeticion.' }
    $canal += '-repeticion'
}
$pipe = [IO.Pipes.NamedPipeServerStream]::new($canal,
    [IO.Pipes.PipeDirection]::InOut,1,[IO.Pipes.PipeTransmissionMode]::Byte,
    [IO.Pipes.PipeOptions]::Asynchronous,4096,4096,$acl)

function New-TemporaryValue {
    $bytes = New-Object byte[] 24
    $rng = [Security.Cryptography.RandomNumberGenerator]::Create()
    try {
        $rng.GetBytes($bytes)
        return [BitConverter]::ToString($bytes).Replace('-','').ToLowerInvariant()
    } finally {
        [Array]::Clear($bytes,0,$bytes.Length)
        $rng.Dispose()
    }
}

function Invoke-AtlasTask([string]$Operation) {
    if ($Operation -notin @('plan','apply','destroy','prepare','run','rf41','demo')) { return 'OLA10 INVALID' }
    if ($Repeticion -and $Operation -in @('plan','apply','destroy','prepare','run','demo','rf41')) {
        if ($Operation -eq 'apply' -and !(Test-Path -LiteralPath (Join-Path $PSScriptRoot '.ola10-destino.json'))) { return 'OLA10 INVALID' }
    }
    if ($Operation -eq 'rf41' -and (!$script:provider -or $script:consumed)) { return 'OLA10 RF41_DISABLED' }
    if ($Operation -eq 'demo' -and (!$Demo -or !$script:provider -or $script:demoConsumed -or !$script:consumed)) { return 'OLA10 DEMO_DISABLED' }
    $info = [Diagnostics.ProcessStartInfo]::new()
    $info.FileName = (Join-Path $PSScriptRoot '..\.venv\Scripts\python.exe')
    $info.WorkingDirectory = $PSScriptRoot
    $info.Arguments = "-I -B operator10b.py $Operation"
    $info.UseShellExecute = $false
    $info.RedirectStandardOutput = $true
    $info.RedirectStandardError = $true
    $info.CreateNoWindow = $true
    $info.EnvironmentVariables.Remove('ANTHROPIC_API_KEY')
    $info.EnvironmentVariables.Remove('OLA10_RF41_KEY')
    $info.EnvironmentVariables.Remove('OLA10_RF41_USD')
    $info.EnvironmentVariables.Remove('OLA10_REPETICION')
    if ($Repeticion) { $info.EnvironmentVariables['OLA10_REPETICION'] = '1' }
    if ($Operation -in @('rf41','demo')) {
        if ($Operation -eq 'rf41') { $script:consumed = $true } else { $script:demoConsumed = $true }
        $info.EnvironmentVariables['OLA10_RF41_KEY'] = [Net.NetworkCredential]::new('', $script:provider).Password
        $info.EnvironmentVariables['OLA10_RF41_USD'] = if ($Operation -eq 'rf41') { $LimiteRF41 } elseif ($Repeticion) { '0.90' } else { '1.00' }
        if (!$Demo -or $script:demoConsumed) {
            $script:provider.Dispose()
            $script:provider = $null
        }
    }
    $info.EnvironmentVariables['TF_VAR_project_id'] = '6b20c24a75683a4de610899e'
    $info.EnvironmentVariables['TF_VAR_credential_epoch'] = $epoch
    $info.EnvironmentVariables['TF_VAR_app_password'] = $app
    $info.EnvironmentVariables['TF_VAR_setup_password'] = $setup
    if ($Operation -in @('plan','apply','destroy')) {
        $info.EnvironmentVariables['MONGODB_ATLAS_CLIENT_ID'] = [Net.NetworkCredential]::new('', $clientId).Password
        $info.EnvironmentVariables['MONGODB_ATLAS_CLIENT_SECRET'] = [Net.NetworkCredential]::new('', $clientSecret).Password
    }
    $child = [Diagnostics.Process]::new()
    $child.StartInfo = $info
    try {
        [void]$child.Start()
        $info.EnvironmentVariables.Clear()
        $stdout = $child.StandardOutput.ReadToEndAsync()
        $stderr = $child.StandardError.ReadToEndAsync()
        $child.WaitForExit()
        $result = $stdout.Result.Trim()
        if ($result -cmatch '^OLA10 [A-Z_0-9= ,.-]{1,180}$') { return $result }
        return 'OLA10 ERROR_RUNNER'
    } finally {
        $info.EnvironmentVariables.Clear()
        $child.Dispose()
    }
}

$provider = $null
$consumed = $false
$demoConsumed = $false
$clientId = $null
$clientSecret = $null
try {
    Write-Host 'Atlas - 02-PRJ-SA-LANGGRAPH. No escribas credenciales en la linea de comandos.'
    $clientId = Read-Host 'Client ID' -AsSecureString
    $clientSecret = Read-Host 'Client Secret' -AsSecureString
    if (!$clientId.Length -or !$clientSecret.Length) { throw 'Falta un valor.' }
    if ($LimiteRF41 -ne '0') {
        $usd = [decimal]::Parse($LimiteRF41, [Globalization.CultureInfo]::InvariantCulture)
        if ($usd -lt 6.724 -or $usd -gt 9) { throw 'Revisa el importe autorizado para RF-41.' }
        $uso = if ($Demo) { 'RF-41 y demostraciones' } else { 'RF-41' }
        $provider = Read-Host "Clave de Anthropic para $uso" -AsSecureString
        if (!$provider.Length) { throw 'Falta la clave de RF-41.' }
    }
    $app = New-TemporaryValue
    $setup = New-TemporaryValue
    $epoch = [DateTimeOffset]::UtcNow.ToUnixTimeSeconds().ToString()
    Write-Host 'Sesion lista. Manten esta ventana abierta. Para finalizar, pulsa Ctrl+C.'
    while ($true) {
        $wait = $pipe.WaitForConnectionAsync()
        while (!$wait.Wait(300)) { }
        try {
            $buffer = New-Object byte[] 16
            $read = $pipe.ReadAsync($buffer,0,$buffer.Length)
            if (!$read.Wait(5000)) { continue }
            $op = [Text.Encoding]::ASCII.GetString($buffer,0,$read.Result).Trim()
            if ($op -ceq 'status') { $result = 'OLA10 READY' }
            elseif ($op -ceq 'capacidad') {
                $result = 'OLA10 SIN_INFERENCIA'
                if ($Repeticion -and $provider -and !$consumed) { $result = 'OLA10 LISTA_REPETICION' }
                elseif ($provider -and !$consumed -and $Demo -and $LimiteRF41 -ceq '9.00') { $result = 'OLA10 LISTA_10G' }
                elseif ($provider -and $consumed -and !$demoConsumed -and $Demo) { $result = 'OLA10 LISTA_DEMO' }
            }
            elseif ($op -cin @('plan','apply','destroy','prepare','run','rf41','demo')) {
                Write-Host "Operacion de ola 10: $op"
                $result = Invoke-AtlasTask $op
                Write-Host $result
            } else { $result = 'OLA10 INVALID' }
            $reply = [Text.Encoding]::ASCII.GetBytes($result)
            $pipe.Write($reply,0,$reply.Length)
            $pipe.WaitForPipeDrain()
        } catch [IO.IOException] {
            Write-Warning 'Canal desconectado. Comprobar el estado antes de reintentar.'
        } finally {
            if ($pipe.IsConnected) { $pipe.Disconnect() }
        }
    }
} finally {
    $pipe.Dispose()
    if ($provider) { $provider.Dispose() }
    if ($clientId) { $clientId.Dispose() }
    if ($clientSecret) { $clientSecret.Dispose() }
    $app = $null
    $setup = $null
}
