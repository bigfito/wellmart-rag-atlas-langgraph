"""Pruebas sin infraestructura del supervisor de integración."""
from io import BytesIO
import json
import os
from queue import Queue
from types import SimpleNamespace
from unittest import TestCase
from unittest.mock import patch

import ensayo


class SupervisorTest(TestCase):
    def test_cotejo_detecta_faltantes_duplicados_y_desfase_de_caducidad(self):
        from cotejo import comprobar
        from unittest.mock import Mock
        db=Mock()
        db.session.find.return_value=[dict(_id='s',expires_at=10)]
        doc=dict(session_id='s',turn_id='t',expires_at=10,engine='langgraph',status='COMPLETED',active=False)
        db.agent_execution.find.return_value=[doc]
        e=dict(session_id='s',metadata=dict(turn_id='t'),expires_at=10)
        pregunta=dict(e,_id='question/t',message_type='USER')
        respuesta=dict(e,_id='end/t',message_type='ASSISTANT')
        db.session_event.find.return_value=[pregunta,respuesta]
        self.assertEqual(comprobar(db)['pares'],1)
        for lote in ([pregunta],[pregunta,pregunta,respuesta],[pregunta,dict(respuesta,expires_at=11)],
                     [pregunta,dict(respuesta,message_type=None,event_type='TURN_FAILED')]):
            db.session_event.find.return_value=lote
            self.assertTrue(comprobar(db)['diferencias'])
        db.session_event.find.return_value=[]
        doc.update(status='FAILED',reason='INTERRUPTED')
        self.assertEqual(comprobar(db)['interrumpidas_sin_pregunta'],1)
        self.assertFalse(comprobar(db)['diferencias'])

    def test_destino_exacto(self):
        cfg=dict(project_id="6b20c24a75683a4de610899e",cluster_id="a"*24,name="bigcluster-langgraph",
                 host="bigcluster-langgraph.abc123.mongodb.net")
        with patch.dict(os.environ,{"OLA10_HOST":cfg["host"],"OLA10_PROJECT_ID":cfg["project_id"],
                                    "OLA10_CLUSTER_ID":cfg["cluster_id"]}), \
             patch.object(ensayo.subprocess,"check_output") as proc:
            proc.return_value=json.dumps(cfg)
            self.assertEqual(ensayo.destino(),cfg["host"])
            for key in cfg:
                proc.return_value=json.dumps(dict(cfg,**{key:"otro"}))
                with self.assertRaises(RuntimeError):
                    ensayo.destino()

    def test_sin_controladores_de_10b_en_el_arranque(self):
        from pathlib import Path
        from tempfile import TemporaryDirectory
        with TemporaryDirectory() as tmp:
            root=Path(tmp)
            clases=root/'target/test-classes'
            pkg=clases/'cloud/bigfito/rag/ola10'
            pkg.mkdir(parents=True)
            for nombre in ('Entradas','Integracion10F','Integracion10F$1','ClonPostgres'):
                (pkg/(nombre+'.class')).touch()
            cp=str(clases)+os.pathsep+'bibliotecas'
            with patch.object(ensayo,'ROOT',root), patch.object(ensayo,'java_cmd',return_value=['java','-cp',cp]):
                with ensayo.clase_ensayo() as java:
                    carpeta=Path(java[2].split(os.pathsep)[0])
                    nombres={p.stem for p in carpeta.rglob('*.class')}
                    self.assertEqual(nombres,{'Integracion10F','Integracion10F$1','ClonPostgres'})
                self.assertFalse(carpeta.exists())

    def test_no_heredar_credenciales(self):
        with patch.dict(os.environ,{"TF_VAR_app_password":"prueba","TF_VAR_setup_password":"prueba",
                                     "MONGODB_ATLAS_CLIENT_SECRET":"prueba","OLA10_TEST":"10F"}):
            self.assertFalse(any(k.startswith(("TF_","MONGODB_","OLA10_")) for k in ensayo.base_env()))

    def test_diagnostico_sin_datos(self):
        q=Queue()
        p=SimpleNamespace(stdout=BytesIO(b"F10 READY 1234\nF10 OK JDBC\nF10 OK A 1\n"
                b"IllegalStateException: contenido no publicable\n at Integracion10F.java:123\n"))
        with patch.object(ensayo,"marca") as m:
            ensayo.salida(p,q)
            self.assertEqual([x.args[0] for x in m.call_args_list],
                             ["JAVA IllegalStateException","JAVA Integracion10F.java:123"])
        self.assertEqual(list(q.queue),["READY 1234","OK JDBC","EXIT"])

    def test_operador_temporal_se_retira_incluso_si_falla_la_prueba(self):
        from unittest.mock import Mock
        db=Mock()
        db.USUARIO.insert_one.return_value.inserted_id=7
        db.USUARIO.delete_one.return_value.deleted_count=1
        with patch.object(ensayo,"marca"), self.assertRaises(ArithmeticError):
            with ensayo.acceso(db) as (nombre,pwd):
                documento=db.USUARIO.insert_one.call_args.args[0]
                self.assertEqual(set(documento),{"username","displayName","passwordHash"})
                self.assertNotIn(pwd,str(documento))
                raise ArithmeticError()
        db.USUARIO.delete_one.assert_called_once_with({"_id":7,"username":nombre})
