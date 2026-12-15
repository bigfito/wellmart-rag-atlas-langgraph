"""Ejecuta el ensayo Java y el servidor WSL con identidad TLS de vida corta."""
import base64
import json
import os
from pathlib import Path
import subprocess
import sys

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / 'pg'))
from check import java_cmd, java_env, base_env
from clone import ROOT


def main() -> None:
    """Mantiene ambos procesos ligados y no materializa secretos en archivos."""
    password = os.environ.pop('TF_VAR_app_password',None)
    env = base_env()
    flags = sys.argv[1:]
    if flags == ['--atlas']:
        dst = json.loads(subprocess.check_output(
            ['terraform', 'output', '-json', 'destino'], cwd=ROOT/'langgraph/terraform'))
        if (dst['project_id'] != os.environ['OLA10_PROJECT_ID']
                or dst['cluster_id'] != os.environ['OLA10_CLUSTER_ID']
                or not dst['host'] or dst['host'] != os.environ.get('OLA10_HOST','')
                or dst['name'] != 'bigcluster-langgraph'):
            raise RuntimeError('Destino de ensayo incorrecto')
        env.update(OLA10_HOST=dst['host'], TF_VAR_app_password=password)
        selection = ROOT/'target/ola10-bloque.txt'
        block = selection.read_text(encoding='ascii').strip() if selection.exists() else 'grafo'
        if block not in ('grafo','persistencia','sonda','sonda-serie','controles-atlas','documental','coste','coste-aislado','coste-4','coste-aislado-4','historial','conciliar','corte-antes','corte-despues'):
            raise RuntimeError('Bloque de 10B desconocido')
        if block in ('sonda','sonda-serie','controles-atlas','coste','coste-4'):
            modo = 'sonda' if block.startswith('coste') else block
            probe = subprocess.run(java_cmd('EnsayoGrafo') + ['--atlas',modo],
                                   cwd=ROOT,env=env,stdin=subprocess.DEVNULL,timeout=300 if modo=='sonda' else 900)
            if block==modo or probe.returncode:
                sys.exit(probe.returncode)
        flags.append(block)
    elif flags:
        raise SystemExit('Opción incorrecta')
    if not flags or flags[-1] not in ('documental','corte-antes','corte-despues'):
        env.update(java_env())
    fault = flags[-1] if flags and flags[-1].startswith('corte-') else 'normal'
    cmd = ['wsl.exe', '-d', 'Ubuntu', '-e', 'bash', '-lc',
           f'exec env OLA10_FAULT={fault} OLA10_PIPE=1 OLA10_CHECK_CHANNEL=1 LANGSMITH_TRACING=false LANGCHAIN_TRACING_V2=false '
           'uv run --offline --no-project --with-requirements langgraph/poc/requirements.txt '
           'python -B langgraph/poc/channel.py']
    with subprocess.Popen(cmd, cwd=ROOT, env=base_env(), stdin=subprocess.PIPE, stdout=subprocess.PIPE) as graph:
        try:
            identity = graph.stdout.readline().strip()
            if not identity or not base64.b64decode(identity, validate=True):
                raise RuntimeError('Grafo no disponible')
            result = subprocess.run(java_cmd('EnsayoGrafo') + flags, cwd=ROOT, env=env,
                                    input=identity+b'\n',timeout=3600)
            if fault!='normal' and result.returncode==0:
                if graph.wait(timeout=8) != {'corte-antes':51,'corte-despues':52}[fault]:
                    raise RuntimeError('Se esperaba la caída del proceso del grafo')
            sys.exit(result.returncode)
        finally:
            graph.stdin.close()
            try:
                graph.wait(timeout=8)
            except subprocess.TimeoutExpired:
                graph.terminate()


if __name__ == '__main__':
    main()
