param(
    [Parameter(Mandatory)]
    [ValidateSet('status','plan','apply','prepare','run','destroy','rf41','demo','capacidad')]
    [string]$Operacion,
    [ValidateSet('grafo','persistencia','sonda','sonda-serie','controles-atlas','documental','coste','coste-aislado','coste-4','coste-aislado-4','historial','inventario','verificar','conciliar','corte-antes','corte-despues','integracion','cortes10f','cotejo','previo10g','diagnostico10g','reponer10g','aplicacion','aplicacion-e2e','clientes-e2e','autoembed','probar-autoembed','revision10j','rf33')]
    [string]$Bloque='grafo',
    [switch]$Repeticion
)
$ErrorActionPreference = 'Stop'
$canal = 'wellmart-ola10-terraform-v1'
if ($Repeticion) { $canal += '-repeticion' }
$pipe = [IO.Pipes.NamedPipeClientStream]::new('.', $canal,
    [IO.Pipes.PipeDirection]::InOut, [IO.Pipes.PipeOptions]::None,
    [Security.Principal.TokenImpersonationLevel]::Identification)
try {
    $pipe.Connect(3000)
    if ($Operacion -in @('run','prepare')) {
        Set-Content -LiteralPath (Join-Path $PSScriptRoot '..\..\target\ola10-bloque.txt') -Value $Bloque -Encoding Ascii
    }
    $bytes = [Text.Encoding]::ASCII.GetBytes($Operacion)
    $pipe.Write($bytes,0,$bytes.Length)
    $buffer = New-Object byte[] 256
    $size = $pipe.Read($buffer,0,$buffer.Length)
    $result = [Text.Encoding]::ASCII.GetString($buffer,0,$size)
    if ($result -cnotmatch '^OLA10 [A-Z_0-9= ,.-]{1,180}$') { throw 'Respuesta no reconocida.' }
    Write-Output $result
    if ($result -cnotmatch '^OLA10 (READY|PLAN ADD=|APPLY_OK|DESTROY_OK|PREPARE_OK|RUN_OK|RF41_OK|DEMO_OK|LISTA_10G|LISTA_REPETICION|LISTA_DEMO)') { exit 1 }
} finally {
    $pipe.Dispose()
}
