"""Contraste local de compilar por turno frente a usar la topología compartida."""
import asyncio
import csv
import sys
from time import perf_counter_ns

from graph import build_graph, run_turn
from test_graph import CanalPrueba


async def comparar():
    writer = csv.writer(sys.stdout, lineterminator="\n")
    writer.writerow(("caso","iter","compilacion","ns","seq"))
    for caso, pasos in (("faq",6),("pedido",10)):
        for vuelta in range(-5,30):
            for reutilizar in (vuelta%2, 1-vuelta%2):
                ws = CanalPrueba(caso)
                inicio = perf_counter_ns()
                await run_turn(ws,graph=None if reutilizar else build_graph())
                duracion = perf_counter_ns()-inicio
                if ws.reply.get("outcome")!="ANSWER" or len(ws.traza)!=pasos:
                    raise RuntimeError("Recorrido diferente")
                writer.writerow((caso,vuelta,"unica" if reutilizar else "por_turno",duracion,pasos))


if __name__ == "__main__":
    asyncio.run(comparar())
