"""Pruebas sin infraestructura del supervisor de integración."""
from io import BytesIO
import hashlib
import json
import os
from queue import Queue
from types import SimpleNamespace
from unittest import TestCase
from unittest.mock import Mock, patch

import ensayo
import clone
import relevo


class SupervisorTest(TestCase):
    def test_cotejo_detecta_faltantes_duplicados_y_desfase_de_caducidad(self):
        from cotejo import comprobar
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
        db=Mock()
        db.USUARIO.delete_one.return_value.deleted_count=1
        with patch.object(ensayo,"marca"), self.assertRaises(ArithmeticError):
            with ensayo.acceso(db) as (nombre,pwd):
                documento=db.USUARIO.insert_one.call_args.args[0]
                self.assertEqual(set(documento),{"_id","username","displayName","passwordHash"})
                self.assertIsInstance(documento["_id"],ensayo.ObjectId)
                self.assertEqual(nombre,documento["username"])
                self.assertNotIn(pwd,str(documento))
                raise ArithmeticError()
        db.USUARIO.delete_one.assert_called_once_with(documento)

    def test_alta_incierta_solo_retira_el_documento_del_ensayo(self):
        for aplicada in (True, False):
            db=Mock()
            registros=[]
            def insertar(doc):
                registros.append(dict(doc, _id=ensayo.ObjectId()))
                if aplicada:
                    registros.append(doc.copy())
                raise TimeoutError("Alta sin respuesta")

            def borrar(filtro):
                for doc in registros:
                    if all(doc[k] == v for k,v in filtro.items()):
                        registros.remove(doc)
                        return SimpleNamespace(deleted_count=1)
                return SimpleNamespace(deleted_count=0)

            db.USUARIO.insert_one.side_effect=insertar
            db.USUARIO.delete_one.side_effect=borrar
            db.USUARIO.count_documents.side_effect=lambda f: sum(
                all(doc[k] == v for k,v in f.items()) for doc in registros)
            with self.subTest(aplicada=aplicada), patch.object(ensayo,"marca"), \
                 self.assertRaisesRegex(TimeoutError,"Alta sin respuesta"):
                with ensayo.acceso(db):
                    self.fail("No debe entregar credenciales sin confirmación")
            alta=db.USUARIO.insert_one.call_args.args[0]
            self.assertEqual(len(registros),1)
            self.assertNotEqual(registros[0]["_id"],alta["_id"])
            db.USUARIO.delete_one.assert_called_once_with(alta)
            if not aplicada:
                db.USUARIO.count_documents.assert_called_once_with({"_id":alta["_id"]})

    def test_operador_modificado_no_se_borra_ni_se_confirma_su_baja(self):
        db=Mock()
        db.USUARIO.delete_one.return_value.deleted_count=0
        with patch.object(ensayo,"marca") as marca, self.assertRaisesRegex(RuntimeError,"Baja"):
            with ensayo.acceso(db):
                original=db.USUARIO.insert_one.call_args.args[0]
                db.USUARIO.count_documents.side_effect=lambda f: int(f=={"_id":original["_id"]})
        self.assertTrue(all(c.args[0]==original for c in db.USUARIO.delete_one.call_args_list))
        marca.assert_not_called()

    def test_baja_incierta_se_concilia_o_falla_sin_marcar_exito(self):
        doc=dict(_id=ensayo.ObjectId(),username="prueba")
        for presente in (0,1):
            usuarios=Mock()
            usuarios.delete_one.side_effect=[TimeoutError(),SimpleNamespace(deleted_count=1)]
            usuarios.count_documents.return_value=presente
            ensayo.retirar_operador(usuarios,doc)
            usuarios.count_documents.assert_called_once_with({"_id":doc["_id"]})
            self.assertEqual(usuarios.delete_one.call_count,1+presente)
        db=Mock()
        db.USUARIO.delete_one.return_value.deleted_count=0
        db.USUARIO.count_documents.return_value=1
        with patch.object(ensayo,"marca") as marca, self.assertRaisesRegex(RuntimeError,"Baja"):
            with ensayo.acceso(db):
                pass
        marca.assert_not_called()


class RelevoTest(TestCase):
    def setUp(self):
        self.ids={nombre: str(i)*64 for i,nombre in enumerate(relevo.ORIGEN,1)}
        self.clon="c"*64
        self.activos=set(self.ids.values())
        self.cambios=[]
        self.parcial=False
        self.metadatos={}
        for nombre,(ruta,destino) in clone.MONTAJES.items():
            montaje=dict(Type="bind",Source=str(clone.HERMANO/ruta),Destination=destino)
            self.metadatos[nombre]=[self.ids[nombre],str(clone.HERMANO),[montaje],"imagen"]
        self.metadatos[relevo.ORIGEN[-1]][2].append(dict(Type="volume",Name="a"*64,Destination="/var/lib/postgresql"))
        volumen=dict(Type="volume",Name=clone.VOLUME,Destination="/var/lib/postgresql")
        self.metadatos[clone.TARGET]=[self.clon,str(clone.HERE),[volumen],"postgres:18.7"]
        for modulo in (clone,relevo):
            self.enterContext(patch.object(modulo,"docker",self.docker))
        self.enterContext(patch.object(relevo,"FIRMA",hashlib.sha256(b"control").hexdigest()))
        self.enterContext(patch.object(relevo,"print",create=True))

    def docker(self,cmd,*args,data=b""):
        if cmd=="ps":
            if "-a" in args:
                return b""
            self.assertIn("--no-trunc",args)
            return "".join(f"{n} {cid}\n" for n,cid in self.ids.items() if cid in self.activos).encode()
        if cmd=="volume":
            if args[0]=="inspect":
                return json.dumps({"com.docker.volume.anonymous":""} if args[-1]=="a"*64 else {}).encode()
            return b""
        if cmd=="inspect":
            _,formato,ref=args
            if ".Mounts" in formato:
                self.assertIn("com.docker.compose.project.working_dir",formato)
                return json.dumps(self.metadatos[ref]).encode()
            if ".State.Running" in formato:
                return json.dumps(ref in self.activos).encode()
            if ".State.Health.Status" in formato:
                self.assertIn(ref,self.activos)
                return b"healthy"
        if cmd=="stop":
            for cid in args[2:]:
                self.cambios.append((cmd,cid))
                self.activos.remove(cid)
                if self.parcial and len(self.cambios)==2:
                    raise RuntimeError("Parada parcial")
            return b""
        if cmd=="start":
            cid,=args
            self.cambios.append((cmd,cid))
            self.assertNotIn(cid,self.activos)
            if cid==self.clon:
                self.assertFalse(self.activos)
            else:
                self.assertNotIn(self.clon,self.activos)
            self.activos.add(cid)
            return b""
        if cmd=="port":
            self.assertEqual(args,(self.clon,"5432/tcp"))
            return b"127.0.0.1:55432"
        if cmd=="exec":
            self.assertEqual(args[1],self.clon)
            if b"current_user" in data:
                return (clone.DB+":"+clone.OWNER).encode()
            if b"shobj_description" in data:
                return b"wellmart-roc-ola10"
            return b"control"
        self.fail("Operación inesperada del relevo")

    def test_fechas_rechaza_volumen_nombrado_o_sin_marca_anonima(self):
        for nombre in ("datos-ajenos","b"*64):
            self.metadatos[relevo.ORIGEN[-1]][2][-1]["Name"]=nombre
            with self.subTest(nombre=nombre), self.assertRaises(RuntimeError):
                with ensayo.ventana():
                    self.fail("Se inició el relevo")
            self.assertFalse(self.cambios)

    def test_identidad_o_montaje_ajeno_no_mueve_contenedores(self):
        for nombre,datos in self.metadatos.items():
            for indice,valor in ((1,str(clone.ROOT)),(2,[dict(datos[2][0],Source=str(clone.ROOT),Name="otro")]),
                                 (2,[dict(datos[2][0],Destination="/otro")])):
                with self.subTest(nombre=nombre,indice=indice), patch.dict(self.metadatos), self.assertRaises(RuntimeError):
                    self.metadatos[nombre]=datos.copy()
                    self.metadatos[nombre][indice]=valor
                    with ensayo.ventana():
                        self.fail("Relevo ajeno")
                self.assertEqual(self.cambios,[])
        self.metadatos[clone.SOURCE][0]="f"*64
        with self.assertRaises(RuntimeError), ensayo.ventana():
            self.fail("Identificador sustituido")
        self.assertEqual(self.cambios,[])

    def test_parada_parcial_restaura_solo_los_detenidos_por_id(self):
        self.parcial=True
        with self.assertRaisesRegex(RuntimeError,"Parada parcial"), ensayo.ventana():
            self.fail("El clon no debió iniciar")
        _,emb,fechas=self.ids.values()
        self.assertEqual(self.cambios,[("stop",fechas),("stop",emb),("start",emb),("start",fechas)])
        self.assertEqual(self.activos,set(self.ids.values()))

    def test_fallo_en_ventana_detiene_clon_antes_de_restaurar_por_id(self):
        with self.assertRaises(ArithmeticError), ensayo.ventana():
            self.assertEqual(self.activos,{self.clon})
            raise ArithmeticError()
        self.assertEqual(self.cambios,[("stop",cid) for cid in reversed(self.ids.values())]
                         + [("start",self.clon),("stop",self.clon)]
                         + [("start",cid) for cid in self.ids.values()])
        self.assertEqual(self.activos,set(self.ids.values()))

    def test_parada_incierta_solo_restaura_si_el_clon_quedo_detenido(self):
        for aplicada in (True,False):
            def sin_acuse(cmd,*args):
                if cmd=="stop" and args[-1]==self.clon:
                    if aplicada:
                        self.docker(cmd,*args)
                    raise TimeoutError()
                return self.docker(cmd,*args)

            error=TimeoutError if aplicada else RuntimeError
            with self.subTest(aplicada=aplicada), patch.object(relevo,"docker",sin_acuse), \
                 self.assertRaises(error), ensayo.ventana():
                pass
            self.assertEqual(self.activos,set(self.ids.values()) if aplicada else {self.clon})

    def test_demo_restaura_postgres_y_fechas_sin_iniciar_embeddings_del_hermano(self):
        pg, emb, fechas = self.ids.values()
        self.activos.remove(emb)
        with self.assertRaises(RuntimeError), ensayo.ventana():
            self.fail("El ensayo estándar no admite estados parciales")
        with ensayo.ventana(permitir_sin_embeddings=True):
            self.assertEqual(self.activos, {self.clon})
        self.assertEqual(self.activos, {pg, fechas})
        self.assertEqual(self.cambios, [("stop", fechas), ("stop", pg), ("start", self.clon),
                                        ("stop", self.clon), ("start", pg), ("start", fechas)])

    def test_sin_origen_activo_solo_mueve_clon(self):
        self.activos.clear()
        with ensayo.ventana():
            self.assertEqual(self.activos,{self.clon})
        self.assertEqual(self.cambios,[("start",self.clon),("stop",self.clon)])

    def test_copia_revalida_identidad_despues_de_exportar(self):
        self.activos={self.ids[clone.SOURCE]}
        def exportar(cid):
            self.assertEqual(cid,self.ids[clone.SOURCE])
            self.metadatos[clone.SOURCE][0]="e"*64
            return b"datos","control"
        with patch.object(clone,"export_snapshot",side_effect=exportar) as exportacion, self.assertRaises(RuntimeError):
            clone.clone()
        exportacion.assert_called_once()
        self.assertEqual(self.cambios,[])
