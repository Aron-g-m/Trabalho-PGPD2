> **P.S.:** Não é possível executar a versão distribuída nos computadores da faculdade por conta do firewall.
>
> **P.P.S.:** Como a versão distribuída não pode ser executada de forma verdadeiramente distribuída nesse ambiente, o arquivo de teste precisa rodar localmente na própria máquina, o que acaba tornando a execução excessivamente lenta por não usufruir dos benefícios de um processamento verdadeiramente distribuído.

# Verificação

## Teste Local

> `javac *.java`

> `java --enable-native-access=ALL-UNNAMED TestPrimes`

É preciso adicionar --enable-native-access=ALL-UNNAMED para permitir executar a afinidade de CPU de verdade (ParallelAffinity e workers com afinidade); do contrário, o acesso nativo é bloqueado pela JVM.

**P.S.:** Substitua `TestPrimes` por `TestPrimesQuick` para rodar testes mais rápidos com valores menores de `N`:
> `java --enable-native-access=ALL-UNNAMED TestPrimesQuick`

---

## Testando Codigo Distribuido Em Multiplos Computadores

1. **Iniciar o Coordenador:**
  Abra o terminal na pasta compilada e execute:
> `java DistributedPrimeCount coordinator PORTA N QUANTIDADE_PARA_CADA_WORKER`

EX: `java DistributedPrimeCount coordinator 6050 10000000 625000`

2. **Iniciar o Worker:**
  Abra o terminal na pasta compilada e execute:

  Para executar com afinidade:
> `java --enable-native-access=ALL-UNNAMED DistributedPrimeCount worker IP_DO_COORDINATOR PORTA THREADS true`

EX: `java --enable-native-access=ALL-UNNAMED DistributedPrimeCount worker 127.0.0.1 6050 4 true`

  Para executar sem afinidade:
> `java DistributedPrimeCount worker IP_DO_COORDINATOR PORTA THREADS false`

EX: `java DistributedPrimeCount worker 127.0.0.1 6050 4 false`