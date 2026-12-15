"""Extremo privado solo para pruebas negativas 10F. La configuración normal no importa este archivo."""
import asyncio
import json
import sys
import uuid
from pathlib import Path

sys.path.insert(0,str(Path(__file__).resolve().parents[1]/'servicio'))
import channel
import pipe
from graph import run_graph
from turn import Turn

numero = 0
intercambio = Turn.exchange


async def con_corte(turn, campos):
    # Entregar FINISH y retirar el canal sin consumir el ACK. En el otro caso,
    # cortar cuando el proveedor de pruebas esté esperando dentro de CALL_MODEL.
    if (numero==8 and campos['type']=='FINISH') or (numero==9 and campos.get('op')=='CALL_MODEL'):
        turn.seq+=1
        if numero==8:
            turn.receiver.cancel()
        await turn.ws.send(json.dumps(dict(v=2,run=turn.run,seq=turn.seq,**campos)))
        await asyncio.sleep(.1 if numero==8 else .8)
        turn.ws.transport.abort()
        raise ConnectionError()
    return await intercambio(turn,campos)


async def control(turn):
    global numero
    numero+=1
    await turn.start()
    if numero<=7:
        base=dict(type='STEP',v=2,run=turn.run,seq=1,op='CONTEXT')
        caso=[dict(run=str(uuid.uuid4())),dict(v=3),dict(seq=2),dict(cliente='no-admitido'),
              dict(type='FINISH',outcome='ANSWER'),dict(op='X'*16500),dict(op='MEMORY')][numero-1]
        if numero==5:
            del base['op']
        if numero==7:
            await turn.ws.send(json.dumps(base))
            await turn.ws.recv()
        await turn.ws.send(json.dumps(dict(base,**caso)))
        await turn.ws.recv()
        return
    async with asyncio.TaskGroup() as group:
        turn.receiver=group.create_task(turn.listen())
        await run_graph(turn)


if __name__=='__main__':
    channel.run_turn=control
    Turn.exchange=con_corte
    asyncio.run(pipe.main())
