# Questão 2 — Contagem distribuída de números primos

Continuação em Java da Questão 1 fornecida pelo grupo. Nesta edição, a Questão 1 também foi complementada e está na pasta `Questao1`. Os fontes da Questão 2 permanecem os mesmos da entrega anterior. A questão 2 é independente, sem bibliotecas externas. Compile cada questão em sua própria pasta: ambas têm uma classe `Test` sem pacote.

## Correspondência com o enunciado e a Questão 1

| Requisito | Implementação |
|---|---|
| Reaproveitar solução concorrente | `ConcurrentPrimeCount`: `ExecutorService`, `Callable` implícito na lambda e `Future`, como `ConcurrentSquareSum` |
| Reaproveitar solução paralela | `ParallelPrimeCount`: `ForkJoinPool` e `RecursiveTask`, como `ParallelSquareSum`; limiar de 10.000 números |
| Coordenador e trabalhadores TCP | `PrimeCoordinator` e `PrimeWorker`, criados na primeira entrega; agora a Questão 1 também possui coordenador e trabalhadores equivalentes |
| Contar primos em [1,N] | `PrimeUtils`: teste determinístico de divisibilidade; 1 não é primo |
| Recuperar falha de trabalhador | Bloco não confirmado volta à fila após desconexão ou timeout de leitura |
| Com e sem afinidade | Mesmo código paralelo, com ou sem restrição externa usando `taskset` no Linux |
| Diferentes números de clientes e comparação | `benchmark.py`, CSV bruto e relatório de medianas, speedup e eficiência |

As designações concorrente e paralela seguem os nomes da Questão 1. Um pool fixo de threads também pode executar em paralelo em CPUs diferentes; a comparação aqui é entre duas estratégias de organização do cálculo, e não uma garantia de que a versão concorrente utiliza somente um núcleo.

## Compilar e verificar

Requisitos: JDK 17 ou superior; Python 3 para testes TCP e medições automáticas; Linux com `taskset` para a etapa de afinidade.

Dentro da pasta `Questao2`:

```sh
mkdir -p out
javac -encoding UTF-8 -d out *.java
java -cp out Test
python3 benchmark.py --test
```

No Windows, crie `out` com `mkdir out` e use `python` no lugar de `python3` se necessário. O Java funciona no Windows, mas o ensaio automatizado de afinidade usa Linux. Caso o ambiente tenha o módulo compilador Java sem o executável `javac`, é possível usar `java com.sun.tools.javac.Main -encoding UTF-8 -d out *.java`.

Teste local, sem rede:

```sh
java -cp out ConcurrentPrimeCount 1000000 4
java -cp out ParallelPrimeCount 1000000 4
```

Ambos devem imprimir `78498`. Esses comandos isolados não substituem a execução distribuída exigida pelo PDF.

## Executar com sockets, em máquinas diferentes

Compile os mesmos arquivos em cada máquina. No coordenador:

```sh
java -cp out PrimeCoordinator 1000000 50000 5000 300000 2
```

Argumentos: `N tamanhoBloco porta [timeoutMs] [clientesIniciais]`. O exemplo conta até 1.000.000, usa blocos de 50.000, porta 5000, timeout de 5 minutos por leitura e aguarda duas conexões iniciais antes de liberar blocos. Depois dessa barreira, novos clientes podem entrar enquanto houver serviço. O padrão de clientes iniciais é 1. A porta 0 seleciona uma porta livre, usada pelos testes.

Em cada uma de duas máquinas trabalhadoras (substitua o IP pelo endereço real do coordenador):

```sh
java -cp out PrimeWorker 192.168.1.10 5000 concurrent 2
```

Para a versão paralela, reinicie o coordenador para um novo ensaio e execute em cada trabalhador:

```sh
java -cp out PrimeWorker 192.168.1.10 5000 parallel 2
```

Argumentos: `host porta concurrent|parallel threads`. Cada trabalhador mantém uma conexão, recebe um bloco, distribui o cálculo por suas threads, devolve a contagem e pede implicitamente o próximo bloco. Clientes são processos/máquinas conectados; threads são unidades internas de cada cliente. Para testar tudo na mesma máquina, use terminais separados e host `127.0.0.1`.

O coordenador imprime `READY porta` e, ao concluir, `RESULT contagem TIME_MS tempo`. Seu tempo começa antes de abrir a porta e inclui espera pelos clientes; não o confunda com a janela de tempo usada pelo benchmark. Libere a porta TCP escolhida no firewall de uma rede de confiança.

### Afinidade de processador

No Linux, consulte as CPUs permitidas:

```sh
taskset -pc $$
```

Se as CPUs 0 e 1 estiverem disponíveis, por exemplo:

```sh
taskset -c 0,1 java -cp out PrimeWorker 192.168.1.10 5000 parallel 2
```

Escolha IDs realmente permitidos na máquina. Para vários clientes na mesma máquina, use conjuntos diferentes quando houver CPUs suficientes. A restrição vale para o processo e suas threads; não fixa individualmente cada tarefa do Fork/Join a um núcleo. A versão sem afinidade é o mesmo comando Java sem `taskset`. O benchmark seleciona automaticamente CPUs permitidas, em grupos com tamanho igual ao número de threads por cliente.

## Medir e reproduzir

```sh
python3 benchmark.py --n 5000000 --block 50000 --threads 2 --clients 1 2 4 --repetitions 3
```

O script abre um coordenador em porta livre, inicia processos clientes reais, valida a concordância dos resultados e gera `resultados/medicoes.csv` e `resultados/Relatorio.md`. Esses arquivos são sobrescritos a cada ensaio. O relatório incluído corresponde a uma execução real neste ambiente. Para 1.000.000, o script também valida a contagem conhecida 78.498; os testes Java usam um crivo independente.

Uma execução prévia por configuração é descartada e três são medidas. Os clientes usam JVMs novas em cada repetição. O cronômetro inclui inicialização das JVMs, comunicação, cálculo e saída dos clientes, mas não a inicialização do coordenador. O relatório apresenta a mediana; o CSV preserva cada repetição. A ordem das configurações é fixa e não há isolamento contra outras cargas do sistema. Para estudar escalabilidade entre máquinas, execute o coordenador e clientes em hosts distintos, registre hardware/rede e mantenha N, bloco, threads e critérios de tempo constantes.

## Protocolo, divisão e recuperação

O coordenador gera os blocos sob demanda, sem armazenar todo [1,N]. Cada mensagem de trabalho contém dois `long` de 64 bits em ordem big-endian (`DataOutputStream`): início e fim inclusivos. O cliente responde com um único `long`, a contagem. `[0,0]` encerra a conexão. Há apenas um bloco em andamento por conexão, portanto a própria conexão identifica qual resultado está sendo aguardado.

Um bloco só é somado depois que o coordenador lê sua resposta completa. Se o cliente cair ou exceder o timeout antes disso, o bloco volta à fila. A conexão antiga é fechada e o resultado não é somado duas vezes. As operações de distribuição, confirmação e devolução usam sincronização. Clientes disponíveis aguardam quando não há blocos livres, mas ainda existem blocos em andamento que podem precisar de reenvio.

A recuperação cobre falhas dos trabalhadores durante a execução. Não há checkpoint em disco: reiniciar o coordenador perde o progresso. Se todos os clientes caírem, o coordenador espera novas conexões. Se a quantidade de conexões iniciais configurada não for atingida, a barreira aguarda. Ajuste o timeout para ser superior ao tempo legítimo de um bloco. O protocolo pressupõe clientes confiáveis: verifica faixa da resposta, mas não prova que o cálculo remoto está correto.

## Algoritmo e escala

Para cada inteiro, exclui valores menores que 2 e múltiplos de 2 e 3; testa possíveis divisores 6k−1 e 6k+1 até a raiz quadrada. A condição `d <= n / d` evita overflow de `d*d`. Não se usa fórmula pronta de quantidade de primos. A contagem cabe em `long`, pois é no máximo N; a divisão dos blocos também evita somas que ultrapassem `Long.MAX_VALUE`.

A abordagem de divisões segue o enunciado de testar cada número e facilita a continuidade do código da Questão 1. Seu custo é alto para N gigantesco (limite superior O(N√N) de trabalho). N = 10^13 é aceito como entrada, mas não foi medido e não deve ser interpretado como viável em prazo curto nesta implementação. Um crivo segmentado seria uma otimização futura, mudando o algoritmo local.

## Verificações realizadas

- Primalidade de todos os inteiros de 0 a 100.000 comparada com crivo independente.
- Contagem com 1, 2, 3 e 4 threads em ambos os modelos.
- Intervalos vazios, 1, 2, 3, 10 e 101; limite superior `Long.MAX_VALUE` composto.
- Contagens TCP conhecidas e bloco final menor que o tamanho configurado.
- Desconexão deliberada após receber um bloco, conferindo reenvio e resultado final.
- Benchmark com 1, 2 e 4 clientes, nos três cenários solicitados.

A Questão 3 está fora deste desenvolvimento.
