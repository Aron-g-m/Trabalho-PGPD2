# Verificação

## Teste Local

> `javac *.java`
> `java --enable-native-access=ALL-UNNAMED Test`

É preciso adicionar --enable-native-access=ALL-UNNAMED para permitir executar a afinidade de CPU de verdade (ParallelAffinity e workers com afinidade); do contrário, o acesso nativo é bloqueado pela JVM.

**P.S.:** Substitua `Test` por `TestQuick` para rodar testes mais rápidos com valores menores de `N`:
> `java --enable-native-access=ALL-UNNAMED TestQuick`

---

## Testando Em Multiplos Computadores

1. **Iniciar o Coordenador:**
   Abra o terminal na pasta compilada e execute:
> `java DistributedSquareSum coordinator PORTA N QUANTIDADE_PARA_CADA_WORKER`
> 
> EX: `java DistributedSquareSum coordinator 5050 1000000000 250000000`

2. **Iniciar o Worker:**
   Abra o terminal na pasta compilada e execute:

   Para executar com afinidade:
> `java --enable-native-access=ALL-UNNAMED DistributedSquareSum worker IP_DO_COORDINATOR PORTA THREADS true`

> EX: `java --enable-native-access=ALL-UNNAMED DistributedSquareSum worker 192.168.1.15 5050 4 true`

   Para executar sem afinidade:
> `java DistributedSquareSum worker IP_DO_COORDINATOR PORTA THREADS false`
> EX: `java DistributedSquareSum worker 192.168.1.15 5050 4 false`
