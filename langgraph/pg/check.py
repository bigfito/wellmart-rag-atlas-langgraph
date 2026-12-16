"""Prepara el acceso transitorio de Java al clon y verifica PG3."""
import os
import subprocess

from clone import DB, ROOT, rotate_role


def base_env() -> dict[str, str]:
    """Entorno sin credenciales para los procesos del ensayo."""
    return {k: v for k, v in os.environ.items() if k.upper() in {
        'PATH', 'JAVA_HOME', 'SYSTEMROOT', 'WINDIR', 'TEMP', 'TMP', 'USERPROFILE',
        'LOCALAPPDATA', 'APPDATA', 'PATHEXT', 'SYSTEMDRIVE'}}


def java_env(*, local=False) -> dict[str, str]:
    """Solo se invoca si el bloque requiere PostgreSQL."""
    env = base_env()
    if local:
        import propio
        from clone import configurar_lector
        password = configurar_lector(propio.validar())
    else:
        password = rotate_role()
    env.update(POSTGRES_DB=DB, POSTGRES_PORT='55432', POSTGRES_COPILOT_USER='wellmart_copilot',
               POSTGRES_COPILOT_PASSWORD=password)
    return env


def java_cmd(main: str, paquete: str = "ola10") -> list[str]:
    """Resuelve las dependencias de prueba que Maven dejó en target."""
    folder = ROOT / 'target'
    jars = (folder / 'ola10-classpath.txt').read_text(encoding='utf-8').strip()
    cp = os.pathsep.join([str(folder / 'test-classes'), str(folder / 'classes'), jars])
    return ['java', '-cp', cp, f'cloud.bigfito.rag.{paquete}.{main}']


if __name__ == '__main__':
    subprocess.run(java_cmd('ClonPostgres'), check=True, env=java_env(), cwd=ROOT)
