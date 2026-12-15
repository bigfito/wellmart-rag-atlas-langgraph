"""Supervisor 10F. Solo el operador Terraform validado le entrega acceso a los dos roles."""
import base64
from contextlib import contextmanager
import hashlib
import json
import os
from pathlib import Path
import queue
import re
import secrets
import socket
import shutil
import tempfile
import subprocess
import sys
import threading
import time
import uuid
from urllib.request import urlopen

import bcrypt
from bson import ObjectId
from playwright.sync_api import sync_playwright, expect
from pymongo import MongoClient
from pymongo.errors import PyMongoError

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT/'langgraph/pg'))
from check import base_env, java_cmd, java_env
from clone import docker, require
from relevo import ventana

OUT = ROOT/'target/10f-control.txt'
GGUF = ROOT/'data/embeddings/voyage-4-nano-Q8_0.gguf'
IMAGE = 'ghcr.io/ggml-org/llama.cpp:server-b13151'
WSL = ['wsl.exe','-d','Ubuntu','-e','bash','-lc',
       'exec env -i HOME=$HOME PATH=$HOME/.local/bin:/usr/local/bin:/usr/bin:/bin OLA10_PIPE=1 '
       'uv run --offline --no-project --with-requirements langgraph/servicio/requirements.txt '
       'python -B langgraph/servicio/pipe.py']


def marca(texto):
    require(re.fullmatch(r'[A-Za-z0-9_.:= -]{1,155}',texto), 'Marca inesperada')
    with OUT.open('a',encoding='ascii') as f:
        print(texto,file=f,flush=True)


def chromium():
    opciones = sorted((Path(os.environ['LOCALAPPDATA'])/'ms-playwright').glob(
        'chromium_headless_shell-*/**/chrome-headless-shell.exe'))
    require(opciones,'Falta Chromium')
    return str(opciones[-1])


def destino():
    cfg=json.loads(subprocess.check_output(['terraform.exe','output','-json','destino'],
                                          env=base_env(),cwd=ROOT/'langgraph/terraform'))
    require(cfg['project_id']==os.environ['OLA10_PROJECT_ID']=='6b20c24a75683a4de610899e'
            and cfg['cluster_id']==os.environ['OLA10_CLUSTER_ID'] and cfg['name']=='bigcluster-langgraph'
            and cfg['host']==os.environ['OLA10_HOST'] and
            re.fullmatch(r'bigcluster-langgraph\.[a-z0-9]+\.mongodb\.net',cfg['host']), 'Destino inválido')
    return cfg['host']


def preflight():
    with GGUF.open('rb') as f:
        require(hashlib.file_digest(f,'sha256').hexdigest() ==
                'c6ed6cc898d50ae1a4492809affadc6c0d023f8ac05c07a37abe20c563152560','Modelo incorrecto')
    require((ROOT/'target/test-classes/cloud/bigfito/rag/ola10/Integracion10F.class').is_file(),'Falta Java')
    docker('image','inspect','-f','{{.Id}}',IMAGE)
    chromium()


@contextmanager
def embeddings():
    nombre='wellmart-roc-ola10-emb-'+secrets.token_hex(4)
    cid=docker('run','--pull=never','--rm','-d','--name',nombre,'-p','127.0.0.1:18082:8080',
               '--mount','type=bind,src='+str(GGUF)+',dst=/models/model.gguf,readonly',
               IMAGE,'-m','/models/model.gguf','--embedding','--host','0.0.0.0','--port','8080',
               '-c','8192','-b','8192','-ub','8192').decode().strip()
    require(re.fullmatch('[a-f0-9]{64}',cid),'Contenedor incorrecto')
    try:
        for _ in range(60):
            try:
                with urlopen('http://127.0.0.1:18082/health',timeout=2) as res:
                    if res.status==200:
                        break
            except OSError:
                pass
            time.sleep(1)
        else:
            raise RuntimeError('Sin embeddings')
        marca('EMBEDDINGS_OK')
        yield
    finally:
        docker('stop','--time','20',cid)


def terminar(p):
    if p.stdin:
        try:
            p.stdin.close()
        except OSError:
            pass
    try:
        p.wait(25)
    except subprocess.TimeoutExpired:
        p.kill()
        p.wait(10)


@contextmanager
def grafo(cortes=False, *, demo=False):
    comando=WSL.copy()
    if demo:
        comando[-1]=comando[-1].replace("OLA10_PIPE=1 ", "OLA10_PIPE=1 OLA10_DEMO_LOCAL=1 ")
    if cortes:
        comando[-1]=comando[-1].replace('servicio/pipe.py','integracion/cortes.py')
    p=subprocess.Popen(comando,cwd=ROOT,env=base_env(),stdin=subprocess.PIPE,stdout=subprocess.PIPE,
                       stderr=subprocess.DEVNULL)
    try:
        q=queue.Queue()
        threading.Thread(target=lambda:q.put(p.stdout.readline(32768)),daemon=True).start()
        cert=q.get(timeout=50)
        require(cert.endswith(b'\n') and 1000<len(base64.b64decode(cert))<16000,'Identidad incorrecta')
        for _ in range(100):
            try:
                with socket.create_connection(('127.0.0.1',8765),timeout=.5):
                    break
            except OSError:
                time.sleep(.1)
        else:
            raise RuntimeError('WSL no disponible')
        marca('WSS_READY')
        yield cert
    finally:
        terminar(p)


def salida(p,q):
    # Ningún mensaje del modelo, cliente, controlador o base se copia a disco.
    fallos=[]
    for linea in p.stdout:
        s=linea.decode('utf8','replace').strip()
        if s=='F10 CORTE JDBC':
            q.put('CORTE JDBC')
        elif re.fullmatch(r'F10 PASO [0-9]{1,2}',s):
            marca(s)
        elif re.fullmatch(r'F10 (READY [0-9]+|OK [A-Z]+)',s):
            q.put(s[4:])
        elif re.search(r'Exception|Error|Failure|\.java:\d+|required a|bean|could not be found|parameter|expected single',s):
            for tag in re.findall(r"(?:bean with name |bean of type |bean named |type )'([a-zA-Z0-9_.]{2,110})'|(?:^|\s)- ([a-zA-Z0-9_]+): defined",s):
                name=''.join(tag)
                if name not in fallos and len(fallos)<23:
                    fallos.append(name)
            for tag in re.findall(r'\b[A-Z][a-zA-Z0-9]+(?:Exception|Error|Failure)\b|(?:Integracion10F|AdmisionDurable|MongoEjecucionRepository|MongoSessionRepository|MotorTurno|ConfiguracionOrquestacion)\.java:\d+',s):
                if tag not in fallos and len(fallos)<14:
                    fallos.append(tag)
    for tag in fallos:
        marca('JAVA '+tag)
    q.put('EXIT')


@contextmanager
def clase_ensayo():
    # Spring escanea los controladores de pruebas si se incorpora todo target/test-classes.
    pkg=Path('cloud/bigfito/rag/ola10')
    with tempfile.TemporaryDirectory(dir=ROOT/'target') as tmp:
        destino=Path(tmp)/pkg
        destino.mkdir(parents=True)
        for patron in ('Integracion10F*.class','ClonPostgres.class'):
            for archivo in (ROOT/'target/test-classes'/pkg).glob(patron):
                shutil.copyfile(archivo,destino/archivo.name)
        cmd=java_cmd('Integracion10F')
        original,resto=cmd[2].split(os.pathsep,1)
        require(Path(original)==ROOT/'target/test-classes','Classpath inesperado')
        cmd[2]=tmp+os.pathsep+resto
        yield cmd


@contextmanager
def servidor(env,cert=None):
    with clase_ensayo() as cmd, ejecutar_app(cmd,env,cert) as sesion:
        yield sesion


@contextmanager
def ejecutar_app(comando,env,cert):
    motor='langgraph' if cert else 'java'
    marca('ARRANQUE '+motor)
    p=subprocess.Popen(comando,cwd=ROOT/'target',
                       env=dict(env,WELLMART_ORQUESTACION_MOTOR=motor),
                       stdin=subprocess.PIPE,stdout=subprocess.PIPE,stderr=subprocess.STDOUT)
    try:
        q=queue.Queue()
        t=threading.Thread(target=salida,args=(p,q),daemon=True)
        t.start()
        if cert:
            p.stdin.write(cert)
            p.stdin.flush()
        token=q.get(timeout=120)
        require(token.startswith('READY '),'Aplicación sin iniciar')
        marca('APP_OK '+motor)
        corte=False
        def ordenar(cmd):
            nonlocal corte
            marca('INICIO '+cmd)
            p.stdin.write((cmd+'\n').encode('ascii'))
            p.stdin.flush()
            if cmd=='INTERRUMPIR':
                require(q.get(timeout=120)=='CORTE JDBC' and p.wait(15)==52,'Corte inesperado')
                corte=True
            else:
                require(q.get(timeout=150)=='OK '+cmd,'Fallo de aplicación')
            marca('OK '+cmd)
        yield 'http://127.0.0.1:'+token.split()[1],ordenar
    finally:
        terminar(p)
        t.join(5)
    require(p.returncode==(52 if corte else 0),'Fin de JVM inesperado')


def retirar_operador(usuarios, documento):
    """Solo retira el alta exacta, incluso si se perdió la respuesta de escritura."""
    try:
        if usuarios.delete_one(documento).deleted_count == 1:
            return
    except (PyMongoError, TimeoutError):
        # Una baja también puede haberse aplicado sin entregar su confirmación.
        pass
    # Si el documento cambió, nunca ampliar el filtro de borrado ni anunciar una baja falsa.
    if usuarios.count_documents({'_id': documento['_id']}):
        require(usuarios.delete_one(documento).deleted_count == 1, 'Baja de usuario')


@contextmanager
def acceso(db):
    user='prueba10f-'+secrets.token_hex(5)
    pwd=secrets.token_hex(24)
    hashed=bcrypt.hashpw(pwd.encode(),bcrypt.gensalt(12,prefix=b'2a')).decode()
    documento=dict(_id=ObjectId(),username=user,passwordHash=hashed,displayName='Ensayo Atlas')
    try:
        db.USUARIO.insert_one(documento)
        yield user,pwd
    finally:
        retirar_operador(db.USUARIO, documento)
        marca('BAJA_OPERADOR_OK')


def carrera(page,url,db,sid,cmd):
    ruta=url+'/home/ejecuciones'
    csrf=page.locator('#query-form input[name=_csrf]').input_value()
    datos={'_csrf':csrf,'consulta':'¿Cuánto tiempo tengo para devolver un producto comprado en Wellmart?',
           'envioId':str(uuid.uuid4()),'conversacionId':sid,'modo':'hibrida'}
    cmd('PAUSA')
    try:
        a=page.request.post(ruta,form=datos)
        require(a.status==202,'Admisión')
        eid=a.json()['executionId']
        cmd('BARRERA')
        b=page.request.post(ruta,form=datos)
        require(b.status==202 and b.json()['repetido'] and b.json()['executionId']==eid,'Reenvío')
        distinto=page.request.post(ruta,form=dict(datos,envioId=str(uuid.uuid4())))
        require(distinto.status==409,'Competidor')
        # Cerrar el lector después de un evento completo, sin cancelar la ejecución.
        inicio=ruta+'/'+eid
        eventos=inicio+'/eventos?conversacionId='+sid
        cursor=page.evaluate(r"""async url => {
          const c=new AbortController();
          const r=await fetch(url,{signal:c.signal,headers:{Accept:"text/event-stream"}});
          const reader=r.body.getReader(), decoder=new TextDecoder();
          let s="";
          try {
            for(let i=0;i<16;i++){
              const {value,done}=await reader.read();
              if(done) break;
              s+=decoder.decode(value,{stream:true});
              const m=s.match(/id:\s*(\d+)[^\n]*\n(?:[^\n]+\n)*\r?\n/);
              if(m) return Number(m[1]);
            }
            return 0;
          } finally {c.abort();}
        }""",eventos)
        require(cursor>0,'Cursor SSE')
        marca('DUPLICADO_409_CORTE_OK')
        c=page.request.post(inicio+'/cancelacion',form=datos)
        require(c.status==202 and c.json()['estado']=='CANCELADA','Cancelación')
    finally:
        cmd('LIBERAR')
    r=page.request.get(eventos,headers={'Accept':'text/event-stream','Last-Event-ID':str(cursor)})
    ids=[int(n) for n in re.findall(rb'(?m)^id:\s*(\d+)',r.body())]
    require(r.status==200 and ids and ids==list(range(cursor+1,cursor+1+len(ids))) and
            len(re.findall(rb'(?m)^event:\s*AGENT_CANCELLED\s*$',r.body()))==1,'Reanudación SSE')
    require(db.agent_execution.count_documents({'_id':eid,'active':False,'outcome':'CANCELLED'})==1,
            'Cierre de cancelación')
    otra=page.context.new_page()
    otra.goto(url+'/home')
    terminal=otra.evaluate("""async url=> (await fetch(url,{headers:{Accept:'text/event-stream'}})).text()""",eventos)
    require(len(re.findall(r'(?m)^event:\s*AGENT_CANCELLED\s*$',terminal))==1,'Segunda pestaña')
    otra.close()
    marca('SSE_REANUDADO_CANCELACION_OK')


def web(url,cred,db,motor,cmd):
    with sync_playwright() as pw:
        browser=pw.chromium.launch(executable_path=chromium(),headless=True,env=base_env())
        try:
            for js in (False,True):
                context=browser.new_context(java_script_enabled=js)
                page=context.new_page()
                page.set_default_timeout(75000)
                marca('LOGIN '+motor+' '+str(js))
                page.goto(url+'/login')
                page.locator('#login-user').fill(cred[0])
                page.locator('#login-password').fill(cred[1])
                page.locator('#login-form button[type=submit]').click()
                page.wait_for_url('**/home**',timeout=20000)
                marca('CONECTAR')
                if page.locator('#conectar').is_enabled():
                    page.locator('#conectar').click()
                expect(page.locator('#customer-query')).to_be_enabled(timeout=60000)
                sid=page.locator('#query-form [name=conversacionId]').input_value()
                require(sid,'Falta conversación')
                antes=db.agent_execution.count_documents(dict(session_id=sid))
                page.locator('#customer-query').fill('Gracias')
                marca('ENVIO '+motor+' '+str(js))
                if js:
                    with page.expect_response(lambda r: '/eventos?' in r.url) as res:
                        page.locator('#send-submit').click()
                    require(res.value.status==200,'SSE')
                    # chat.js cierra deliberadamente el lector tras el terminal. Verificar el DOM
                    # antes de solicitar al servidor la reproducción exacta del mismo flujo.
                    expect(page.locator('[data-turno-respuesta]').last).to_be_visible(timeout=30000)
                    require(res.value.url.startswith(url+'/home/ejecuciones/'),'Ruta SSE')
                    replay=page.request.get(res.value.url,headers={'Accept':'text/event-stream'})
                    require(replay.status==200,'Reproducción SSE')
                    cuerpo=replay.body()
                    require(len(re.findall(rb'(?m)^event:\s*AGENT_COMPLETED\s*$',cuerpo))==1,'Terminal SSE')
                else:
                    with page.expect_response(lambda r:r.url==url+'/home' and r.request.method=='POST') as res:
                        page.locator('#send-submit').click()
                    require(res.value.status==200,'POST')
                filtro=dict(session_id=sid,active=False,engine=motor,status='COMPLETED',outcome='LOCAL')
                require(db.agent_execution.count_documents(dict(session_id=sid))==antes+1 and
                        db.agent_execution.find_one(filtro),'Reserva incoherente')
                page.goto(url+'/home')
                expect(page.locator('#query-form')).to_be_visible()
                require(db.agent_execution.count_documents(dict(session_id=sid))==antes+1,'Repetición')
                marca('WEB_OK '+motor+' '+('SSE' if js else 'FORM'))
                if js and motor=='langgraph':
                    carrera(page,url,db,sid,cmd)
                context.close()
        finally:
            browser.close()


def main():
    OUT.write_text('',encoding='ascii')
    preflight()
    if sys.argv[1:]==['--preflight']:
        with grafo():
            marca('PREFLIGHT_OK')
        return
    require(sys.argv[1:] in (['integracion'],['cortes10f']),'Argumentos')
    host=destino()
    setup=os.environ.pop('TF_VAR_setup_password')
    password=os.environ.pop('TF_VAR_app_password')
    with MongoClient('mongodb+srv://'+host,username='ola10_setup',password=setup,authSource='admin',
                     serverSelectionTimeoutMS=20000,timeoutMS=40000) as admin:
        db=admin.wellmart
        require(db.faq.count_documents({})==87 and db.policy.count_documents({})==228,'Corpus incorrecto')
        marca('CORPUS_OK')
        with ventana(),embeddings(),acceso(db) as cred:
            env=java_env()
            env.update(WELLMART_ATLAS_HOST=host,OLA10_TEST='10F',OLA10_ENVIO=str(uuid.uuid4()),
                       MONGODB_ATLAS_URI='mongodb+srv://wellmart_app:'+password+'@'+host+'/wellmart?authSource=admin',
                       EMBEDDINGS_URL='http://127.0.0.1:18082/v1/embeddings',
                       OLA10_POSTGRES_COPILOT_PASSWORD=env['POSTGRES_COPILOT_PASSWORD'])
            if sys.argv[1]=='cortes10f':
                with grafo(True) as cert,servidor(env,cert) as (_,cmd):
                    cmd('CORTES')
                require(db.agent_execution.count_documents({'active':True})==0,'Quedaron reservas')
                return
            with grafo() as cert,servidor(env,cert) as (url,cmd):
                cmd('JDBC')
                web(url,cred,db,'langgraph',cmd)
                cmd('ATLAS')
                cmd('CANCELAR')
                cmd('RESERVAR')
                cmd('INTERRUMPIR')
            with servidor(env) as (url,cmd):
                cmd('CONCILIAR')
                cmd('REPLAY')
                web(url,cred,db,'java',cmd)
            require(db.agent_execution.count_documents({'active':True})==0,'Quedaron reservas')
        marca('RESTAURADO')
    marca('FINAL_OK')


if __name__=='__main__':
    try:
        main()
    except Exception as exc:
        import traceback
        for f in traceback.extract_tb(exc.__traceback__):
            if Path(f.filename).name in ('ensayo.py','relevo.py','clone.py','check.py'):
                marca(type(exc).__name__+' '+Path(f.filename).name+':'+str(f.lineno))
        raise SystemExit(1) from None
