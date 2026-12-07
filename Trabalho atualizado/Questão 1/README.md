# Questão 1 — Soma dos quadrados distribuída

Complemento do código original do grupo. Mantém os cálculos por laços, `ExecutorService` na versão concorrente e `ForkJoinPool` na versão paralela. Não usa fórmula fechada no cálculo de produção. A fórmula aparece somente nos testes para verificar o resultado.

## Alterações

- `SquareCoordinator.java`: servidor TCP que distribui blocos inclusivos de [1,N], consolida resultados com `BigInteger` e recoloca blocos na fila após desconexão ou timeout.
- `SquareWorker.java`: cliente TCP que executa o modo concurrent ou parallel, com número configurável de threads.
- `ConcurrentSquareSum.java` e `ParallelSquareSum.java`: mantêm os modelos originais e expõem cálculo por intervalo para uso nos clientes.
- `SquareUtils.java`: núcleo comum de soma exata. A parte alta do acumulador de 128 bits é convertida como unsigned; antes de ultrapassar 128 bits, o acumulado é transferido para `BigInteger`. Isso evita os problemas da conversão com sinal original e permite parcelas grandes sem perder precisão. Os produtos são calculados por `i*i` (bits baixos) e `Math.multiplyHigh` (bits altos).
- `Test.java`: testes automáticos de correção, inclusive intervalos curtos próximos de 10^13 e Long.MAX_VALUE. Esses testes NÃO significam executar todo [1,10^13].
- `benchmark.py`: clientes TCP reais em processos locais, com 1, 2 e 4 clientes; versões concorrente e paralela, com e sem afinidade; CSV e relatório.
- `Resultados_originais.txt`: preserva as medições fornecidas pelo grupo. São dados históricos do código original, não resultados desta versão.

Os antigos arquivos `.class` não são distribuídos nesta pasta: recompile para evitar executar binários desatualizados.

## Compilar e testar

Requisito: JDK 17 ou superior. Entre em `Questao1`:

```sh
mkdir out
javac -encoding UTF-8 -d out *.java
java -cp out Test
```

Se `out` já existe, não é necessário criá-la novamente. Em ambientes com o módulo compilador, mas sem o comando `javac`, use `java com.sun.tools.javac.Main -encoding UTF-8 -d out *.java`.

Teste de integração TCP (Python 3):

```sh
python3 benchmark.py --test
```

No Windows, pode ser necessário usar `python` em vez de `python3`.

## Executar com dois trabalhadores

No computador coordenador:

```sh
java -cp out SquareCoordinator 50000000 1000000 5000 300000 2
```

Argumentos: `N tamanhoBloco porta [timeoutMs] [clientesIniciais]`.
O exemplo soma até 50 milhões, distribui blocos de 1 milhão, usa a porta 5000, espera no máximo 5 minutos por resposta de bloco e aguarda duas conexões iniciais antes de liberar o cálculo.

Em cada computador trabalhador, após compilar os fontes:

```sh
java -cp out SquareWorker 192.168.1.10 5000 concurrent 2
```

Substitua o IP pelo endereço real do coordenador. Para o modo paralelo, inicie uma nova execução do coordenador e use:

```sh
java -cp out SquareWorker 192.168.1.10 5000 parallel 2
```

Argumentos do trabalhador: `host porta modo threads`. Todos os trabalhadores de um ensaio devem usar o mesmo modo e a mesma quantidade de threads para facilitar a comparação.

O computador coordenador também pode executar um trabalhador, em outro terminal. Para testar em uma só máquina, use `127.0.0.1` e inicie coordenador e trabalhadores em terminais distintos. O coordenador não realiza o cálculo dos blocos por conta própria.

O resultado do exemplo é `41666667916666675000000`. O coordenador imprime `RESULT soma TIME_MS tempo`. Seu tempo inclui a espera inicial pelas conexões; não é equivalente ao tempo do benchmark automático. Para ensaios remotos, registre esse critério e inicie os trabalhadores de maneira consistente; não misture essa medida com a tabela local.

### Cada integrante em sua casa

Os trabalhadores precisam conseguir alcançar o coordenador. Uma VPN que permita comunicação entre os computadores fornece um endereço de rede virtual: use o IP do coordenador nessa VPN. Um IP privado da rede doméstica não costuma ser acessível diretamente pela internet. Libere a porta TCP escolhida no firewall para a rede de confiança. O programa não configura a VPN ou o roteador; ele se conecta pela rede já configurada.

### Afinidade no Linux

Consulte os IDs de CPUs permitidos:

```sh
taskset -pc $$
```

Exemplo, somente se as CPUs 0 e 1 estiverem permitidas:

```sh
taskset -c 0,1 java -cp out SquareWorker 192.168.1.10 5000 parallel 2
```

Sem afinidade adicional, retire `taskset -c 0,1`. O comando restringe o processo Java e suas threads a esse conjunto de CPUs lógicas; não fixa cada thread individualmente. Em uma mesma máquina, prefira conjuntos distintos para clientes distintos quando houver CPUs suficientes. O benchmark seleciona IDs permitidos automaticamente. Java/TCP funciona no Windows, mas o ensaio automatizado de afinidade requer Linux e `taskset`.

## Comparar desempenho

```sh
python3 benchmark.py --n 1000000000 --block 1000000 --threads 2 --clients 1 2 4 --repetitions 3
```

Gera `resultados/medicoes.csv` e `resultados/Relatorio.md`; os arquivos são sobrescritos por novos ensaios. As medições entregues usam N=1.000.000.000 e foram feitas em uma máquina com TCP local, não em computadores remotos. Há uma execução descartada por configuração e três medidas, cada uma com JVMs novas. A medição inclui inicialização e encerramento dos trabalhadores, comunicação e cálculo; o coordenador já está escutando. A tabela usa medianas e compara speedup contra a primeira quantidade de clientes de cada modo/afinidade. Repetições em computadores do grupo são necessárias para caracterizar a distribuição real pela rede.

A versão concorrente também pode executar threads simultaneamente em vários núcleos. Os nomes seguem a Questão 1 original: comparam organização por pool fixo e por Fork/Join.

## Escala e limites

N=10^13 é aceito. A aritmética foi corrigida para preservar a exatidão; o trabalho continua exigindo N iterações. Não foi executado todo esse intervalo e não há promessa de tempo para essa escala. Aumente N gradualmente e ajuste blocos e timeout com base em medições. O tamanho do bloco controla trabalho por mensagem e custo de repetir um bloco após falha.

O protocolo manda dois `long` big-endian por bloco. A resposta é uma string decimal de `BigInteger`, via `writeUTF/readUTF`; [0,0] indica término. Uma conexão mantém apenas um bloco em andamento. O coordenador aceita uma única resposta por bloco e retorna à fila blocos sem confirmação quando a conexão falha. Clientes são considerados confiáveis; a validação de faixa não prova o resultado remoto.

Se todos os trabalhadores caírem, o coordenador aguarda novas conexões. A barreira inicial também aguarda se o número configurado não for atingido. Não há checkpoint em disco: uma queda do coordenador perde o progresso. Use timeout maior que o tempo legítimo de cálculo de um bloco.
