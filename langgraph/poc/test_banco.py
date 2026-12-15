"""Controles sin red ni lanzadores reales. Ejecutar desde la raíz con python.exe -B."""
import csv
from pathlib import Path
import tempfile
import unittest
from unittest.mock import patch, Mock

import resultados
import resultados_sonda
import run


class BancoTest(unittest.TestCase):
    def test_serie_sonda_y_rechazo_de_muestras_invalidas(self):
        with tempfile.TemporaryDirectory() as folder:
            path = Path(folder)/'serie.csv'
            header = 'utc,coleccion,operacion,ns,resultados,estado\n'
            rows = [f'2026-12-15T07:46:00Z,{c},{op},{n*1_000_000},1,OK\n'
                    for n in [101,102,103,104,105,106,*range(1,31)]
                    for c,op in resultados_sonda.CLAVES]
            path.write_text(header+''.join(rows),encoding='utf-8')
            self.assertIn('| FAQ | VECTOR | 101,00 | 15,50 | 29,00 | 30,00 |',
                          resultados_sonda.resumen(path))
            for error in ('',rows[0],rows[1].replace('OK','ERROR'),
                          rows[1].replace(',1,OK',',0,OK'),rows[1].replace('101000000','0')):
                with self.subTest(error=error),self.assertRaises(ValueError):
                    path.write_text(header+rows[0]+error+''.join(rows[2:]),encoding='utf-8')
                    resultados_sonda.resumen(path)

    def test_presupuesto_incluye_arranque_y_compara_sin_redondear(self):
        rows=[dict(iter=i,r=r,h=h,pedido=p,estado='OK',conciliacion='NO_APLICA',
                   total=1_000_000_000+(500_000_000 if r==3 else 0),tls=1,maxima=1)
              for i in range(-6,30) for r in range(4) for h in (0,100) for p in (0,1)]
        self.assertIn('cumplen',resultados.presupuesto(rows))
        self.assertIn('Sin aprobación',resultados.presupuesto(rows[:-1]))
        for k,v in [('estado','ERROR'),('tls',3_000_000_000),('maxima',2_000_000_000),
                    ('total',90_000_000_000),('conciliacion','INCIERTO')]:
            with self.subTest(k=k):
                self.assertIn('Sin aprobación',resultados.presupuesto([dict(rows[0],**{k:v}),*rows[1:]]))
        rows[-1]['total']+=1
        self.assertIn('cumplen',resultados.presupuesto(rows))
        rows[-17]['total']+=1
        self.assertIn('Pedido con 100 previos',resultados.presupuesto(rows))

    def test_archivo_historico_inmutable(self):
        path = Path(__file__).resolve().parents[1]/'evidencia/B12-aislado.csv'
        self.assertEqual(resultados.resumen(path),path.with_suffix('.md').read_text(encoding='utf-8'))

    def test_corte_con_fases_e_intentos_sin_fila(self):
        with tempfile.TemporaryDirectory() as folder:
            csvfile = Path(folder)/'b12.csv'
            csvfile.write_text('iter,r,h,pedido,estado,fase,conciliacion\n'
                               '-6,1,0,0,ERROR,POLICY,NO_APLICA\n',encoding='utf-8')
            csvfile.with_suffix('.fases').write_text(
                'iter,r,h,pedido,utc,fase\n-6,1,0,0,2026-01-01T00:00:00Z,PREPARAR\n'
                '-6,0,0,0,2026-01-01T00:00:00Z,BUSQUEDA\n'
                '-6,0,0,0,2026-01-01T00:00:01Z,FAQ\n',encoding='utf-8')
            text = resultados.resumen(csvfile)
            self.assertIn('Fallos en POLICY = 1',text)
            self.assertIn('sin fila final en FAQ = 1',text)
            self.assertIn('574',text)
            self.assertNotIn('Δ p95',text)

    def test_resumen_matriz_completa(self):
        with tempfile.TemporaryDirectory() as folder:
            path = Path(folder)/'m.csv'
            base = Path(__file__).resolve().parents[1]/'evidencia/B12-aislado.csv'
            with base.open(encoding='utf-8') as origen, path.open('w',newline='',encoding='utf-8') as destino:
                data = csv.DictReader(origen)
                extra = ('preparar busqueda faq policy modelo herramienta jdbc pregunta ttl_pregunta '
                         'commit_pregunta leer_sesion terminal contar insertar sesion ttl_eventos '
                         'ttl_ejecuciones commit pool ack verificar previos_mod eventos_mod ejec_mod').split()
                writer = csv.DictWriter(destino,fieldnames=data.fieldnames+extra+['fase','conciliacion'])
                writer.writeheader()
                for row in data:
                    writer.writerow(dict(row,**dict.fromkeys(extra,0),fase='VERIFICAR',
                                         conciliacion='NO_APLICA'))
            text = resultados.resumen(path)
            self.assertIn('479 de 480',text)
            self.assertIn('Fallos en VERIFICAR = 1',text)
            self.assertIn('Renovación por turno verificado',text)

    def test_documental_y_cortes_no_solicitan_postgres(self):
        with tempfile.TemporaryDirectory() as folder:
            raiz=Path(folder)
            (raiz/'target').mkdir()
            destino=dict(project_id='p',cluster_id='c',host='ejemplo',name='bigcluster-langgraph')
            for bloque in ('documental','corte-antes','corte-despues'):
                (raiz/'target/ola10-bloque.txt').write_text(bloque,encoding='ascii')
                with self.subTest(bloque=bloque), patch.object(run,'ROOT',raiz), \
                     patch.object(run.sys,'argv',['run.py','--atlas']), \
                     patch.dict(run.os.environ,{'OLA10_PROJECT_ID':'p','OLA10_CLUSTER_ID':'c',
                                               'OLA10_HOST':'ejemplo'},clear=True), \
                     patch.object(run,'java_env',side_effect=AssertionError('JDBC no requerido')), \
                     patch.object(run.subprocess,'check_output',return_value=run.json.dumps(destino)), \
                     patch.object(run.subprocess,'Popen',side_effect=RuntimeError('inicio de WSL')) as wsl:
                    with self.assertRaisesRegex(RuntimeError,'inicio de WSL'):
                        run.main()
                    wsl.assert_called_once()
                    self.assertNotIn('TF_VAR_app_password',wsl.call_args.kwargs['env'])

    def test_sonda_y_fallo_previo_no_inician_otros_servicios(self):
        with tempfile.TemporaryDirectory() as folder:
            raiz = Path(folder)
            (raiz/'target').mkdir()
            destino = dict(project_id='p',cluster_id='c',host='ejemplo',name='bigcluster-langgraph')
            for bloque,rc in (('sonda',0),('sonda',1),('sonda-serie',0),('sonda-serie',1),('controles-atlas',0),('controles-atlas',1),('coste',1),('coste-4',1)):
                (raiz/'target/ola10-bloque.txt').write_text(bloque,encoding='ascii')
                with self.subTest(bloque=bloque,rc=rc), patch.object(run,'ROOT',raiz), \
                     patch.object(run.sys,'argv',['run.py','--atlas']), \
                     patch.dict(run.os.environ,{'OLA10_PROJECT_ID':'p','OLA10_CLUSTER_ID':'c',
                                               'OLA10_HOST':'ejemplo'},clear=True), \
                     patch.object(run,'java_cmd',return_value=['java']), \
                     patch.object(run,'java_env') as pg, patch.object(run.subprocess,'Popen') as wsl, \
                     patch.object(run.subprocess,'check_output',return_value=run.json.dumps(destino)), \
                     patch.object(run.subprocess,'run',return_value=Mock(returncode=rc)) as probe:
                    with self.assertRaises(SystemExit) as fin:
                        run.main()
                    self.assertEqual(rc,fin.exception.code)
                    self.assertEqual(['java','--atlas','sonda' if bloque.startswith('coste') else bloque],probe.call_args.args[0])
                    pg.assert_not_called()
                    wsl.assert_not_called()


if __name__ == '__main__':
    unittest.main()
