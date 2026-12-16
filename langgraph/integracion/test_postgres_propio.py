"""Pruebas sin Docker para el ciclo de vida y la protección del respaldo."""
from pathlib import Path
from tempfile import TemporaryDirectory
from unittest import TestCase
from unittest.mock import call, patch

from langgraph.demo_local import propio
import respaldo


class ServiciosPropios(TestCase):
    def setUp(self):
        carpeta = Path(self.enterContext(TemporaryDirectory())).resolve()
        self.data = carpeta / 'data' / 'postgres'
        self.version = self.data / '18' / 'docker' / 'PG_VERSION'
        self.enterContext(patch.object(propio, 'DATA', self.data))
        self.docker = self.enterContext(patch.object(propio.c, 'docker'))
        self.compose = self.enterContext(patch.object(propio, 'compose'))
        self.montajes = [
            {'Type': 'bind', 'Source': str(self.data), 'Destination': '/var/lib/postgresql'},
            {'Type': 'volume', 'Name': propio.PROJECT + '_socket', 'Destination': '/var/run/postgresql'},
        ]
        self.enterContext(patch.object(propio.c, 'inspeccionar',
                                       return_value=('pg', self.montajes, propio.IMAGE)))

    def preparar_clon(self):
        self.version.parent.mkdir(parents=True)
        self.version.write_bytes(b'18\n')

    def comprobar_rechazo(self):
        with self.assertRaisesRegex(RuntimeError, 'clon'):
            with propio.servicios():
                self.fail()
        self.compose.assert_not_called()
        self.docker.assert_not_called()

    def test_no_crea_base_vacia(self):
        self.comprobar_rechazo()
        self.assertFalse(self.data.exists())
        self.version.parent.mkdir(parents=True)
        self.comprobar_rechazo()
        self.version.write_bytes(b'17\n')
        self.comprobar_rechazo()

    def test_rechaza_enlaces(self):
        self.preparar_clon()
        with patch.object(Path, 'is_junction', autospec=True, side_effect=lambda p: p == self.data):
            self.comprobar_rechazo()
        (self.data / 'otra_version').hardlink_to(self.version)
        self.comprobar_rechazo()

    def test_arranca_clon_y_elimina_solo_socket_propio(self):
        self.preparar_clon()
        inicial = {}
        actual = {'postgres': ('pg', 'running'), 'fechas': ('f', 'running')}
        self.docker.side_effect = [b'127.0.0.1:55432', propio.SOCKET.encode(), b'']
        with patch.object(propio, 'estado', side_effect=[inicial, actual]), \
                patch.object(propio.c, 'target_sql', side_effect=[
                    propio.firma('control'), 'control', 'regla|0\n' * 50]):
            with propio.servicios():
                self.assertEqual(self.compose.call_args.args[0], 'up')
        self.assertEqual([llamada.args[0] for llamada in self.compose.call_args_list],
                         ['create', 'up', 'down'])
        self.assertEqual(self.docker.call_args, call('volume', 'rm', propio.SOCKET))

    def test_no_arranca_con_montaje_ajeno(self):
        self.preparar_clon()
        self.montajes[0]['Source'] = str(self.data.parent / 'otro')
        with patch.object(propio, 'estado', return_value={'postgres': ('pg', 'exited')}), \
                self.assertRaisesRegex(RuntimeError, 'Montajes'):
            with propio.servicios():
                self.fail()
        self.compose.assert_not_called()
        self.docker.assert_not_called()

    def test_inspecciona_contenedor_nuevo_antes_de_arrancar(self):
        self.preparar_clon()
        self.montajes[0]['Source'] = str(self.data / '..' / 'postgres')
        self.docker.return_value = b''
        with patch.object(propio, 'estado', side_effect=[{}, {'postgres': ('pg', 'created')}]), \
                self.assertRaisesRegex(RuntimeError, 'Montajes'):
            with propio.servicios():
                self.fail()
        self.assertEqual(self.compose.call_args_list, [
            call('create', '--no-recreate', 'postgres'), call('down', '--timeout', '45')])

    def test_preserva_servicios_previos_incluso_ante_error(self):
        self.preparar_clon()
        inicial = {'postgres': ('pg', 'running')}
        actual = dict(inicial, fechas=('f', 'running'))
        with patch.object(propio, 'estado', side_effect=[inicial, actual]), \
                patch.object(propio, 'validar', side_effect=RuntimeError('datos')), \
                self.assertRaisesRegex(RuntimeError, 'datos'):
            with propio.servicios():
                self.fail()
        self.assertEqual(propio.SERVICIOS, ('postgres', 'fechas'))
        self.assertEqual([llamada.args[0] for llamada in self.compose.call_args_list], ['up'])
        self.assertEqual(self.docker.call_args_list, [call('stop', '--time', '45', 'f'), call('rm', 'f')])

    def test_no_admite_volumen_del_ensayo(self):
        self.montajes[0] = {'Type': 'volume', 'Name': propio.c.VOLUME, 'Destination': '/var/lib/postgresql'}
        with self.assertRaisesRegex(RuntimeError, 'Montajes'):
            propio.validar()
        self.docker.assert_not_called()

    def test_rechaza_socket_ajeno(self):
        self.montajes[1]['Name'] = 'otro_socket'
        with self.assertRaisesRegex(RuntimeError, 'Montajes'):
            propio.validar()
        self.docker.assert_not_called()

    def test_verificacion_rechaza_una_infraccion(self):
        with patch.object(propio.c, 'target_sql', return_value='regla|0\n'*49 + 'regla|1'), \
                self.assertRaisesRegex(RuntimeError, 'pedidos'):
            propio.verificar_pedidos('pg')

    def test_no_sobrescribe_destino(self):
        (self.data / '18').mkdir(parents=True)
        with patch.object(respaldo, 'DATA', self.data), \
                patch.object(respaldo, 'leer', return_value=(b'PGDMP', 'firma')), \
                self.assertRaisesRegex(RuntimeError, 'ya existe'):
            respaldo.restaurar(Path('origen.dump'))
        self.docker.assert_not_called()

    def test_respaldo_alterado_no_toca_docker(self):
        with TemporaryDirectory() as carpeta, patch.object(respaldo, 'CARPETA', Path(carpeta)), \
                patch.object(respaldo, 'DATA', self.data):
            ruta = Path(carpeta) / 'prueba.dump'
            ruta.write_bytes(b'PGDMP-incompleto')
            ruta.with_suffix('.json').write_text('{"origen":"wellmart.retail","sha256":"otro"}')
            with self.assertRaisesRegex(RuntimeError, 'Respaldo'):
                respaldo.restaurar(ruta)
            self.docker.assert_not_called()
