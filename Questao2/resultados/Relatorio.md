# Comparação de desempenho — Questão 2

N = 5,000,000; bloco = 50,000; 2 threads por cliente; 3 repetições medidas por configuração.

| Modelo | Afinidade | Clientes | Mediana (ms) | Speedup | Eficiência |
|---|---|---:|---:|---:|---:|
| concurrent | Não | 1 | 465.010 | 1.000 | 100.0% |
| concurrent | Não | 2 | 326.622 | 1.424 | 71.2% |
| concurrent | Não | 4 | 246.633 | 1.885 | 47.1% |
| parallel | Não | 1 | 467.912 | 1.000 | 100.0% |
| parallel | Não | 2 | 305.294 | 1.533 | 76.6% |
| parallel | Não | 4 | 229.233 | 2.041 | 51.0% |
| parallel | Sim | 1 | 547.134 | 1.000 | 100.0% |
| parallel | Sim | 2 | 287.785 | 1.901 | 95.1% |
| parallel | Sim | 4 | 198.833 | 2.752 | 68.8% |

## Interpretação dos resultados

Todas as 27 execuções medidas retornaram **348.513 primos**. Com quatro clientes, o pool fixo levou 246,633 ms e o Fork/Join sem afinidade levou 229,233 ms (aproximadamente 7,1% menos tempo). O Fork/Join com afinidade levou 198,833 ms, aproximadamente 13,3% menos tempo que a mesma versão sem afinidade com quatro clientes.

A afinidade não melhorou todas as configurações: com um cliente, a mediana subiu de 467,912 ms para 547,134 ms. Portanto, os dados sustentam uma melhora apenas nas configurações medidas com dois e quatro clientes, sem permitir afirmar que afinidade sempre acelera o programa. Os speedups ficaram abaixo do crescimento no número de clientes; inicialização, comunicação, criação de pools por bloco e escalonamento contribuem para a diferença. O experimento não isolou a contribuição individual de cada custo.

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
