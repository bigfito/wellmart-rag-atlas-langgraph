"""Simula el ciclo de 10B en carpetas temporales sin red ni credenciales."""
import io
import json
import tempfile
import unittest
from contextlib import redirect_stdout
from pathlib import Path
from types import SimpleNamespace
from unittest.mock import patch

import operator10b as op


class MetricasTest(unittest.TestCase):
    def test_informe_de_capacidad_sin_metricas_ni_eventos(self):
        cluster=dict(groupId=op.PROJECT_ID,id='a'*24,diagnosis='NO_METRICS')
        def read(path,effective=False):
            if path.endswith('/status'):
                return dict(changeStatus='APPLIED')
            if effective:
                return dict(id=cluster['id'],effectiveReplicationSpecs=[
                    dict(regionConfigs=[dict(electableSpecs=dict(instanceSize='M20'))])])
            raise OSError()
        with tempfile.TemporaryDirectory() as tmp:
            op.inspect_resize(read,cluster,Path(tmp),'test')
        self.assertEqual(cluster['diagnosis'],'NO_METRICS STATUS_APPLIED EFFECTIVE_M20 NO_EVENTS')

    def test_nivel_efectivo_puede_diferir_del_solicitado(self):
        def spec(nivel):
            return [dict(regionConfigs=[dict(electableSpecs=dict(instanceSize=nivel))])]
        detail=dict(replicationSpecs=spec('M20'))
        self.assertEqual(op.capacity(detail),'SPEC_M20')
        detail['effectiveReplicationSpecs']=spec('M10')
        self.assertEqual(op.capacity(detail),'SPEC_M20 EFFECTIVE_M10')

    def test_eventos_solo_del_despliegue_y_sin_identidades(self):
        stamp='2026-12-15T08:00:00Z'
        event=dict(clusterName=op.CLUSTER,created=stamp,eventTypeName='CLUSTER_READY',username='operador')
        data=dict(results=[event,dict(event,clusterName='otro'),dict(event,created='2026-12-12T08:00:00Z'),
                           dict(event,eventTypeName='USER_ACTION')])
        self.assertEqual(op.cluster_events(data,dict(createDate='2026-12-15T07:17:26Z')),
                         [dict(utc=stamp,event='CLUSTER_READY')])

    def test_metricas_del_primario_y_del_disco_conservan_la_url_de_atlas(self):
        def responder(request,timeout):
            base='https://cloud.mongodb.com/api/'
            self.assertTrue(request.full_url.startswith(base))
            path=request.full_url[len(base):]
            project='atlas/v2/groups/'+op.PROJECT_ID
            url=project+'/processes/primary:27017'
            measure='/measurements?granularity=PT1M&period=PT30M'
            sample=dict(measurements=[dict(name='CPU_USER',units='PERCENT',
                        dataPoints=[dict(timestamp='2026-12-15T07:40:00Z',value=3.1)])])
            data={'oauth/token':dict(access_token=''), 'atlas/v2':dict(ipAddress='8.8.8.8'),
                  project:dict(id=op.PROJECT_ID,name=op.PROJECT),
                  project+'/clusters':dict(results=[dict(name=op.CLUSTER,groupId=op.PROJECT_ID,stateName='IDLE')]),
                  project+'/processes':dict(results=[dict(typeName='REPLICA_PRIMARY',id='primary:27017')]),
                  url+measure:sample,url+'/disks':dict(results=[dict(partitionName='data')]),
                  url+'/disks/data'+measure:sample}[path]
            return io.BytesIO(json.dumps(data).encode('ascii'))
        env=dict(MONGODB_ATLAS_CLIENT_ID='',MONGODB_ATLAS_CLIENT_SECRET='',TF_VAR_project_id=op.PROJECT_ID)
        with tempfile.TemporaryDirectory() as tmp, patch.dict(op.os.environ,env), \
                patch.object(op,'HERE',Path(tmp)/'langgraph'/'terraform'), \
                patch.object(op,'BINDING',Path(tmp)/'destino.json'), \
                patch.object(op.sys,'argv',['operator10b.py','plan']), \
                patch.object(op,'build_opener',return_value=SimpleNamespace(open=responder)):
            target=Path(tmp)/'target'
            target.mkdir()
            _,cluster=op.identity()
            self.assertNotIn('diagnosis',cluster)
            file,=target.glob('ola10-metricas-*.json')
            self.assertEqual([r['name'] for r in json.loads(file.read_text())],['CPU_USER','DATA_CPU_USER'])


class DestinoTest(unittest.TestCase):
    def setUp(self):
        folder=tempfile.TemporaryDirectory()
        self.addCleanup(folder.cleanup)
        self.root=Path(folder.name)
        for key,value in [('HERE',self.root),('BINDING',self.root/'destino.json')]:
            p=patch.object(op,key,value)
            p.start()
            self.addCleanup(p.stop)
        self.out=io.StringIO()
        self.p=redirect_stdout(self.out)
        self.p.__enter__()
        self.addCleanup(self.p.__exit__,None,None,None)
        self.etiqueta='ola10-20261215070000000000'
        self.id='a'*24
        self.pin=dict(project_id=op.PROJECT_ID,name=op.CLUSTER,ensayo=self.etiqueta,cluster_id=self.id)
        self.remote=dict(id=self.id,groupId=op.PROJECT_ID,name=op.CLUSTER,stateName='IDLE',
                         tags=[dict(key=op.TAG,value=self.etiqueta)])
        self.cluster=dict(project_id=op.PROJECT_ID,name=op.CLUSTER,cluster_id=self.id,
                          tags={op.TAG:self.etiqueta})
        self.fake=patch.object(op,'terraform',side_effect=AssertionError("Terraform no autorizado"))
        self.tf=self.fake.start()
        self.addCleanup(self.fake.stop)
        api=patch.object(op,'identity',return_value=('192.0.2.10',self.remote))
        self.api=api.start()
        self.addCleanup(api.stop)

    def state(self,resources):
        records=[]
        for address,attributes in resources.items():
            tipo,nombre=address.split('.')
            records.append(dict(type=tipo,name=nombre,mode='managed',instances=[dict(attributes=attributes)]))
        (self.root/'terraform.tfstate').write_text(json.dumps(dict(resources=records)),encoding='utf8')

    def plan(self,kind,addresses):
        changes=[dict(type="planned_change",change=dict(resource=dict(addr=addr),action=kind))
                 for addr in addresses]
        counts=dict(add=0,change=0,remove=0)
        counts[{'create':'add','delete':'remove','update':'change'}[kind]]=len(addresses)
        changes.append(dict(type='change_summary',changes=counts))
        return SimpleNamespace(returncode=0,stdout=b'\n'.join(json.dumps(x).encode() for x in changes))

    def test_nuevo_ensayo_10f_parte_de_m20_sin_modificar_estado(self):
        self.api.return_value=('192.0.2.10',None)
        def simular(*args,env):
            self.assertEqual(args[0],'plan')
            self.assertEqual(env['TF_VAR_nivel'],'M20')
            return self.plan('create',op.RESOURCES)
        self.tf.side_effect=simular
        op.manage('plan')
        self.assertFalse(op.BINDING.exists())
        self.assertIn('PLAN ADD=5 UPDATE=0 DELETE=0',self.out.getvalue())

    def test_preparacion_y_sonda_validan_el_destino_al_finalizar(self):
        here=self.root/'langgraph'/'terraform'
        (self.root/'target').mkdir()
        (self.root/'target'/'ola10-bloque.txt').write_text('verificar',encoding='ascii')
        config=dict(self.pin,host=op.CLUSTER+'.demo.mongodb.net')
        for action in ('prepare','run'):
            with self.subTest(action=action), patch.object(op,'HERE',here), \
                    patch.object(op.sys,'argv',['operator10b.py',action]), \
                    patch.dict(op.os.environ,{'TF_VAR_setup_password':'','TF_VAR_app_password':''}), \
                    patch.object(op,'destination',return_value=config) as destination, \
                    patch.object(op.subprocess,'run',return_value=SimpleNamespace(returncode=0)) as child:
                op.main()
                child.assert_called_once()
                if action=='prepare':
                    self.assertEqual(child.call_args.args[0][-1],'--verificar')
                self.assertEqual(destination.call_count,2)
                self.assertIn('OLA10 '+action.upper()+'_OK',self.out.getvalue())
                self.api.assert_not_called()

    def replica(self,nivel):
        return dict(self.cluster,replication_specs=[dict(region_configs=[dict(
            provider_name='GCP',region_name='CENTRAL_US',
            electable_specs=dict(instance_size=nivel,node_count=3),
            auto_scaling=dict(compute_enabled=False,disk_gb_enabled=True))])])

    def test_ampliacion_solo_en_el_destino_vinculado(self):
        op.save_binding(self.pin)
        resources=dict.fromkeys(op.RESOURCES)
        resources[op.ADDRESS]=self.replica('M10')
        with patch.object(op,'local_resources',return_value=resources):
            with self.assertRaises(SystemExit):
                op.request_m20('b'*24)
            op.request_m20(self.id)
            def simular(*args,env):
                if '-detailed-exitcode' in args:
                    self.assertEqual(env['TF_VAR_nivel'],'M10')
                else:
                    self.assertEqual(env['TF_VAR_nivel'],'M20')
                    if args[0]=='plan':
                        return self.plan('update',[op.ADDRESS])
                    resources[op.ADDRESS]=self.replica('M20')
                return SimpleNamespace(returncode=0)
            self.tf.side_effect=simular
            op.manage('apply')
            self.assertEqual(self.tf.call_count,3)
            self.assertEqual(op.read_binding(),dict(self.pin,nivel='M20'))
            self.assertIn('APPLY_OK',self.out.getvalue())

    def test_rechazar_cambios_adicionales_y_reemplazo(self):
        op.save_binding(dict(self.pin,nivel='M20'))
        resources=dict.fromkeys(op.RESOURCES)
        resources[op.ADDRESS]=self.replica('M10')
        with patch.object(op,'local_resources',return_value=resources):
            for plan in (self.plan('update',op.RESOURCES),self.plan('delete',[op.ADDRESS]),
                         self.plan('create',[op.ADDRESS]),self.plan('update',[])):
                self.tf.reset_mock()
                self.tf.side_effect=[SimpleNamespace(returncode=0),plan]
                with self.assertRaises(SystemExit):
                    op.manage('apply')
                self.assertEqual(self.tf.call_count,2)
            self.tf.side_effect=[SimpleNamespace(returncode=2)]
            with self.assertRaises(SystemExit):
                op.manage('apply')
            self.assertIn('BASELINE_NOT_CLEAN',self.out.getvalue())

    def test_rechazar_actualizacion_sin_solicitud(self):
        op.save_binding(self.pin)
        self.state({op.ADDRESS:self.replica('M10')})
        self.tf.side_effect=[self.plan('update',[op.ADDRESS])]
        with self.assertRaises(SystemExit):
            op.manage('apply')
        self.assertEqual(self.tf.call_count,1)

    def test_plan_limpio_sin_efectos(self):
        self.api.return_value=('192.0.2.10',None)
        self.tf.side_effect=[self.plan('create',op.RESOURCES)]
        op.manage('plan')
        self.assertIn('ADD=5 UPDATE=0 DELETE=0',self.out.getvalue())
        self.assertFalse(op.BINDING.exists())
        self.assertEqual(self.tf.call_count,1)

    def test_alta_liga_id_nuevo_y_baja_solo_sus_cinco_recursos(self):
        self.api.side_effect=[('',None),('',self.remote),('',self.remote),('',self.remote),('',None)]
        def simular(*args,env):
            eliminar='-destroy' in args
            tag=env['TF_VAR_ensayo']
            if args[0]=='plan':
                return self.plan('delete' if eliminar else 'create',op.RESOURCES)
            self.assertEqual(args[0],'apply')
            self.assertEqual(op.read_binding()['ensayo'],tag)
            if eliminar:
                self.assertEqual(op.read_binding()['cluster_id'],self.id)
                self.state({})
            else:
                self.remote['tags'][0]['value']=tag
                base=dict(project_id=op.PROJECT_ID)
                scope=[dict(name=op.CLUSTER,type='CLUSTER')]
                self.state({
                    op.ADDRESS:dict(self.cluster,tags={op.TAG:tag}),
                    'mongodbatlas_custom_db_role.app':dict(base,role_name='ola10_copiloto'),
                    'mongodbatlas_project_ip_access_list.cliente':dict(base,comment='Wellmart ROC 10B'),
                    'mongodbatlas_database_user.app':dict(base,username='wellmart_app',scopes=scope),
                    'mongodbatlas_database_user.preparacion':dict(base,username='ola10_setup',scopes=scope),
                })
            return SimpleNamespace(returncode=0)
        self.tf.side_effect=simular
        op.manage('apply')
        self.assertEqual(set(op.read_binding()),{'project_id','cluster_id','name','ensayo','nivel_inicial'})
        self.assertEqual(op.read_binding()['nivel_inicial'],'M20')
        self.assertEqual(op.read_binding()['cluster_id'],self.id)
        op.manage('destroy')
        self.assertFalse(op.BINDING.exists())
        self.assertFalse(op.local_resources())

    def test_no_adopta_por_nombre(self):
        for action in ('plan','apply','destroy'):
            with self.assertRaises(SystemExit):
                op.manage(action)
        self.tf.assert_not_called()

    def test_exige_identidad_remota_completa(self):
        op.save_binding(self.pin)
        self.state({op.ADDRESS:self.cluster})
        for cambio in [dict(groupId='b'*24),dict(id='b'*24),dict(name='otro'),dict(tags=[]),
                       dict(tags=[dict(key=op.TAG,value='otro')])]:
            self.api.return_value=('192.0.2.10',dict(self.remote,**cambio))
            with self.assertRaises(SystemExit):
                op.manage('destroy')
        self.tf.assert_not_called()

    def test_rechaza_estado_ajeno(self):
        op.save_binding(self.pin)
        for cambio in [dict(cluster_id='b'*24),dict(project_id='b'*24),dict(name='otro'),dict(tags={})]:
            self.state({op.ADDRESS:dict(self.cluster,**cambio)})
            with self.assertRaises(SystemExit):
                op.manage('destroy')
        self.tf.assert_not_called()

    def test_importar_solo_si_la_creacion_propia_se_interrumpio(self):
        op.save_binding(dict(self.pin,cluster_id=None))
        with self.assertRaises(SystemExit):
            op.deployment('plan',self.remote,{})
        self.tf.assert_not_called()
        def importar(*args,env):
            self.assertEqual(args[0],'import')
            self.assertEqual(env['TF_VAR_ensayo'],self.etiqueta)
            self.state({op.ADDRESS:self.cluster})
            return SimpleNamespace(returncode=0)
        self.tf.side_effect=importar
        op.deployment('apply',self.remote,{})
        self.assertEqual(op.read_binding(),self.pin)

    def test_un_id_confirmado_no_se_reimporta_si_desaparece_el_estado(self):
        op.save_binding(self.pin)
        with self.assertRaises(SystemExit):
            op.manage('destroy')
        self.tf.assert_not_called()

    def test_plan_ajeno_o_incompleto_no_autoriza_baja(self):
        op.save_binding(self.pin)
        self.state({op.ADDRESS:self.cluster})
        for plan in (self.plan('delete',['mongodbatlas_project.otro']),
                     self.plan('delete',[]),self.plan('update',[op.ADDRESS])):
            self.tf.side_effect=[plan]
            with self.assertRaises(SystemExit):
                op.manage('destroy')

    def test_cambio_de_id_entre_plan_y_baja(self):
        op.save_binding(self.pin)
        self.state({op.ADDRESS:self.cluster})
        self.tf.side_effect=[self.plan('delete',[op.ADDRESS])]
        self.api.side_effect=[('',self.remote),('',dict(self.remote,id='b'*24))]
        with self.assertRaises(SystemExit):
            op.manage('destroy')
        self.assertEqual(self.tf.call_count,1)
        self.assertTrue(op.BINDING.exists())

    def test_baja_confirma_estado_e_inventario_vacios(self):
        op.save_binding(self.pin)
        self.state({op.ADDRESS:self.cluster})
        def simular(*args,env):
            self.assertIn('-destroy',args)
            if args[0]=='plan':
                return self.plan('delete',[op.ADDRESS])
            self.assertEqual(args[0],'apply')
            self.state({})
            return SimpleNamespace(returncode=0)
        self.tf.side_effect=simular
        self.api.side_effect=[('',self.remote),('',self.remote),('',None)]
        op.manage('destroy')
        self.assertFalse(op.BINDING.exists())
        self.assertIn('DESTROY_OK',self.out.getvalue())

    def test_no_se_repite_baja_si_solo_falta_confirmacion(self):
        op.save_binding(self.pin)
        self.api.return_value=('',None)
        op.manage('destroy')
        self.tf.assert_not_called()
        self.assertFalse(op.BINDING.exists())

    def test_solo_host_srv_del_destino_vinculado(self):
        op.save_binding(self.pin)
        self.state({op.ADDRESS:self.cluster})
        self.tf.side_effect=[SimpleNamespace(returncode=0,stdout=json.dumps(dict(self.pin,host=host)))
                             for host in ('','otro.demo.mongodb.net',op.CLUSTER+'.demo.mongodb.net')]
        with patch.dict(op.os.environ,{'TF_VAR_project_id':op.PROJECT_ID}):
            for _ in range(2):
                with self.assertRaises(SystemExit):
                    op.destination({})
            self.assertEqual(op.destination({})['cluster_id'],self.id)


if __name__=='__main__':
    unittest.main()
