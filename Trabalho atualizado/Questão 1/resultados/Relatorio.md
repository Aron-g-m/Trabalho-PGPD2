# Comparação de desempenho — Questão 1

N = 1,000,000,000; bloco = 1,000,000; 2 threads por cliente; 3 repetições medidas por configuração.

| Modelo | Afinidade | Clientes | Mediana (ms) | Speedup | Eficiência |
|---|---|---:|---:|---:|---:|
| concurrent | Não | 1 | 1150.170 | 1.000 | 100.0% |
| concurrent | Não | 2 | 760.651 | 1.512 | 75.6% |
| concurrent | Não | 4 | 572.198 | 2.010 | 50.3% |
| parallel | Não | 1 | 1139.542 | 1.000 | 100.0% |
| parallel | Não | 2 | 771.491 | 1.477 | 73.9% |
| parallel | Não | 4 | 651.240 | 1.750 | 43.7% |
| parallel | Sim | 1 | 1327.175 | 1.000 | 100.0% |
| parallel | Sim | 2 | 763.616 | 1.738 | 86.9% |
| parallel | Sim | 4 | 572.479 | 2.318 | 58.0% |

## Método e limites

Tempo de parede desde antes de iniciar os clientes até todos encerrarem: inclui criação das JVMs, conexões, cálculo e término dos clientes. O coordenador já estava escutando. Uma execução prévia por configuração é descartada; cada repetição cria JVMs novas, portanto não equivale a aquecimento do JIT na mesma JVM.

Todos os clientes são processos na mesma máquina e usam TCP em localhost. Estes dados não medem uma rede entre máquinas físicas. Speedup usa a mediana da primeira quantidade de clientes do mesmo modelo e afinidade; eficiência divide o speedup pela razão de clientes. Threads por cliente permanecem constantes, mas o total de threads cresce com o número de clientes.

A afinidade restringe cada processo cliente a um conjunto de CPUs lógicas permitido pelo sistema, herdado pelas threads da JVM. Não é pinagem individual de cada thread Java nem garantia de núcleos físicos exclusivos. Sem afinidade significa ausência de restrição adicional à máscara do ambiente. Caso faltem CPUs, os conjuntos são reutilizados.

Em uma carga curta, inicialização das JVMs, disputa por CPU e custos dos pools podem dominar: mais clientes ou afinidade não garantem menor tempo. Execute novamente nas máquinas do grupo, com intervalos maiores, antes de generalizar. Os valores de N = 10^13 são exemplos de escala do enunciado; não foram executados.

## Ambiente

- Sistema: Linux-6.18.64-x86_64-with-glibc2.41
- CPUs lógicas visíveis: 9
- CPUs permitidas: [0, 1, 2, 3, 4, 5, 6, 7, 8]
- Java: openjdk version "21.0.13.1" 2026-11-17
