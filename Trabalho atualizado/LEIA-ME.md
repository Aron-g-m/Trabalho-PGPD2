# Trabalho PGPD — Questões 1 e 2

## O que mudou nesta edição

A Questão 1 foi complementada: coordenador e clientes TCP, divisão dinâmica em blocos, reenvio após falha do trabalhador, soma exata com BigInteger e acumulador de 128 bits com descarregamento antes de overflow, testes com clientes e afinidade Linux. Os modelos ExecutorService e ForkJoinPool foram mantidos. A fórmula de soma aparece apenas como referência nos testes, nunca no cálculo distribuído.

A pasta `Questao1` contém a versão atualizada; substitui o uso da antiga pasta `Questão 1` para execução. O ZIP original enviado pelo grupo permanece como fonte histórica. A tabela original foi conservada como `Resultados_originais.txt`.

## Execução rápida da Questão 1

1. Instale JDK 17+ em cada computador e abra o terminal na pasta `Questao1`.
2. Compile em cada computador:

```sh
mkdir out
javac -encoding UTF-8 -d out *.java
```

3. No coordenador:

```sh
java -cp out SquareCoordinator 50000000 1000000 5000 300000 2
```

4. Em dois terminais/processos trabalhadores (na mesma máquina ou máquinas distintas):

```sh
java -cp out SquareWorker IP_DO_COORDENADOR 5000 parallel 2
```

Troque `IP_DO_COORDENADOR` por `127.0.0.1` para teste local ou pelo IP alcançável do coordenador na rede/VPN. O último argumento do coordenador indica quantas conexões aguardar para começar. Um computador pode executar coordenador e trabalhador em terminais separados. Use `concurrent` no lugar de `parallel` para o outro modelo, reiniciando o coordenador a cada ensaio.

Em casas diferentes, configure antes uma VPN que permita a comunicação entre os computadores e libere a porta TCP 5000 no firewall para essa rede. O programa não estabelece a VPN. As instruções de afinidade, testes e parâmetros estão no README de cada questão.

## Revisão da Questão 2

Não é necessário alterar seu código para acompanhar a atualização da Questão 1: já possui coordenador, trabalhadores TCP, os dois modos de cálculo, recuperação de blocos e benchmark com afinidade. Ela permanece independente e foi recompilada e testada novamente. Apenas a documentação foi atualizada nesta edição.

As questões agora seguem o mesmo desenho de distribuição, mas usam executáveis próprios: SquareCoordinator/SquareWorker e PrimeCoordinator/PrimeWorker. Não misture os clientes entre coordenadores. Se rodar as duas questões simultaneamente no mesmo host, use portas diferentes.

Ajustes ainda relevantes à Questão 2:

- Para desempenho próximo de N=10^13, substituir a divisão tentativa por um algoritmo mais eficiente, como crivo segmentado, e medir a nova versão. O código atual aceita o valor, mas não foi validado em toda essa escala. Esse ajuste não foi realizado nesta edição.
- Complementar os resultados com testes entre computadores do grupo. As medições existentes são TCP em localhost, não rede remota.
- Para comparar resultados remotos, registrar máquinas, quantidade de trabalhadores, threads por trabalhador, N, blocos, afinidade, repetições e critério de tempo. Não tratar o tempo do coordenador (que inclui a espera inicial) como equivalente ao cronômetro do benchmark local.

## Evidências incluídas

Questão 1: testes de correção e de recuperação TCP; 27 medições com N=10^9, 1/2/4 clientes e 2 threads por cliente, nas três configurações. Dados em `Questao1/resultados`.

Questão 2: medições anteriores com N=5 milhões preservadas em `Questao2/resultados`; testes locais e de recuperação TCP repetidos nesta revisão.

Não foi executado todo [1,10^13] em nenhuma das questões. Na Questão 1 foram testados intervalos curtos em valores altos para verificar exatidão aritmética, incluindo overflow de 128 bits. Isso não mede o tempo de executar o intervalo gigante completo.

Compile cada questão separadamente: ambas possuem `Test.java` sem pacote. Os arquivos compilados não acompanham o pacote; a compilação evita incompatibilidades entre versões do Java.
