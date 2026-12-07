#!/usr/bin/env python3
"""Benchmark TCP local: Python 3, Java compilado em out; taskset no Linux."""
import argparse, csv, os, platform, shutil, socket, statistics, struct, subprocess, time
from pathlib import Path
ROOT = Path(__file__).resolve().parent
JAVA = ['java', '-cp', str(ROOT / 'out')]

def run(n, clients, mode, threads, block, affinity=False, failure=False):
    children=[]
    coordinator=subprocess.Popen(JAVA+['SquareCoordinator',str(n),str(block),'0','2000' if failure else '300000',str(1 if failure else clients)], stdout=subprocess.PIPE, stderr=subprocess.PIPE,text=True)
    children.append(coordinator)
    try:
        ready=coordinator.stdout.readline().strip()
        if not ready.startswith('READY '): raise RuntimeError(ready+coordinator.stderr.read())
        port=int(ready.split()[1])
        if failure:
            with socket.create_connection(('127.0.0.1',port)) as dead:
                data=b''
                while len(data)<16: data+=dead.recv(16-len(data))
                assert struct.unpack('>qq',data)==(1,min(n,block))
            # Cliente desconecta depois de receber um bloco, antes de devolver o resultado.
        cpus=sorted(os.sched_getaffinity(0)) if hasattr(os,'sched_getaffinity') else []
        start=time.perf_counter()
        for i in range(clients):
            prefix=[]
            if affinity:
                chosen=[cpus[(i*threads+j)%len(cpus)] for j in range(threads)]
                prefix=['taskset','-c',','.join(map(str,chosen))]
            worker=subprocess.Popen(prefix+JAVA+['SquareWorker','127.0.0.1',str(port),mode,str(threads)],stdout=subprocess.PIPE,stderr=subprocess.PIPE,text=True)
            children.append(worker)
        for worker in children[1:]:
            out,err=worker.communicate(timeout=180)
            if worker.returncode: raise RuntimeError(err)
        elapsed=(time.perf_counter()-start)*1000
        out,err=coordinator.communicate(timeout=15)
        if coordinator.returncode: raise RuntimeError(err)
        count=int(out.split('RESULT ')[1].split()[0])
        if failure and 'Reenviando' not in err: raise AssertionError('Reenvio não observado')
        return count,elapsed
    finally:
        for proc in children:
            if proc.poll() is None: proc.kill()
            proc.wait()

def main():
    ap=argparse.ArgumentParser()
    ap.add_argument('--n',type=int,default=1000000000)
    ap.add_argument('--threads',type=int,default=2)
    ap.add_argument('--block',type=int,default=1000000)
    ap.add_argument('--repetitions',type=int,default=3)
    ap.add_argument('--clients',type=int,nargs='+',default=[1,2,4])
    ap.add_argument('--test',action='store_true')
    args=ap.parse_args()
    if min(args.n,args.threads,args.block,args.repetitions,*args.clients)<1: ap.error('valores devem ser positivos')
    if args.test:
        for n,expected in [(1,1),(2,5),(10,385),(100000,333338333350000)]:
            for mode in ['concurrent','parallel']:
                count,_=run(n,1,mode,2,17000,failure=True)
                assert count==expected,(n,mode,count)
        print('OK: TCP, ambos os modos, último bloco e recuperação de desconexão')
        return
    configs=[('concurrent',False),('parallel',False)]
    if shutil.which('taskset') and hasattr(os,'sched_getaffinity'): configs.append(('parallel',True))
    else: print('Afinidade não disponível; executar no Linux para completar comparação.')
    rows=[]
    for mode,aff in configs:
        for clients in args.clients:
            for rep in range(args.repetitions+1):
                count,ms=run(args.n,clients,mode,args.threads,args.block,aff)
                assert count==args.n*(args.n+1)*(2*args.n+1)//6
                if rep:
                    rows.append(dict(n=args.n,clients=clients,threads=args.threads,block=args.block,mode=mode,affinity=aff,repetition=rep,count=count,ms=round(ms,3)))
                    print(mode,aff,clients,rep,count,round(ms,2),flush=True)
    assert len({r['count'] for r in rows})==1
    results=ROOT/'resultados'; results.mkdir(exist_ok=True)
    with (results/'medicoes.csv').open('w',newline='') as f:
        w=csv.DictWriter(f,fieldnames=list(rows[0])); w.writeheader(); w.writerows(rows)
    text=['# Comparação de desempenho — Questão 1','',f'N = {args.n:,}; bloco = {args.block:,}; {args.threads} threads por cliente; {args.repetitions} repetições medidas por configuração.','',
          '| Modelo | Afinidade | Clientes | Mediana (ms) | Speedup | Eficiência |','|---|---|---:|---:|---:|---:|']
    for mode,aff in configs:
        baseline=statistics.median(r['ms'] for r in rows if r['mode']==mode and r['affinity']==aff and r['clients']==args.clients[0])
        for clients in args.clients:
            median=statistics.median(r['ms'] for r in rows if r['mode']==mode and r['affinity']==aff and r['clients']==clients)
            speed=baseline/median
            efficiency=speed/(clients/args.clients[0])
            text.append(f'| {mode} | {"Sim" if aff else "Não"} | {clients} | {median:.3f} | {speed:.3f} | {efficiency:.1%} |')
    text+=['','## Método e limites','',
    'Tempo de parede desde antes de iniciar os clientes até todos encerrarem: inclui criação das JVMs, conexões, cálculo e término dos clientes. O coordenador já estava escutando. Uma execução prévia por configuração é descartada; cada repetição cria JVMs novas, portanto não equivale a aquecimento do JIT na mesma JVM.',
    '', 'Todos os clientes são processos na mesma máquina e usam TCP em localhost. Estes dados não medem uma rede entre máquinas físicas. Speedup usa a mediana da primeira quantidade de clientes do mesmo modelo e afinidade; eficiência divide o speedup pela razão de clientes. Threads por cliente permanecem constantes, mas o total de threads cresce com o número de clientes.',
    '', 'A afinidade restringe cada processo cliente a um conjunto de CPUs lógicas permitido pelo sistema, herdado pelas threads da JVM. Não é pinagem individual de cada thread Java nem garantia de núcleos físicos exclusivos. Sem afinidade significa ausência de restrição adicional à máscara do ambiente. Caso faltem CPUs, os conjuntos são reutilizados.',
    '', 'Em uma carga curta, inicialização das JVMs, disputa por CPU e custos dos pools podem dominar: mais clientes ou afinidade não garantem menor tempo. Execute novamente nas máquinas do grupo, com intervalos maiores, antes de generalizar. Os valores de N = 10^13 são exemplos de escala do enunciado; não foram executados.',
    '', '## Ambiente','',f'- Sistema: {platform.platform()}',f'- CPUs lógicas visíveis: {os.cpu_count()}',f'- CPUs permitidas: {sorted(os.sched_getaffinity(0)) if hasattr(os,"sched_getaffinity") else "não disponível"}',f'- Java: {subprocess.run(["java","-version"],capture_output=True,text=True).stderr.splitlines()[0]}']
    quota=Path('/sys/fs/cgroup/cpu.max')
    if quota.exists(): text.append(f'- cpu.max (cgroup): {quota.read_text().strip()} (quota/período em microssegundos; max indica ausência de limite nesse nível).')
    (results/'Relatorio.md').write_text('\n'.join(text)+'\n')
if __name__=='__main__': main()
