# Verificação

## Teste Local

> `javac *.java`
> `java --enable-native-access=ALL-UNNAMED Test`

É preciso adicionar --enable-native-access=ALL-UNNAMED para permitir executar a afinidade de CPU de verdade (ParallelAffinity e workers com afinidade); do contrário, o acesso nativo é bloqueado pela JVM.

**P.S.:** Substitua `Test` por `TestQuick` para rodar testes mais rápidos com valores menores de `N`:
> `java --enable-native-access=ALL-UNNAMED TestQuick`

---

## Testando Em Multiplos Computadores

1. **Iniciar o Coordenador (Windows PC 1):**
   Abra o terminal na pasta compilada e execute:

   java DistributedSquareSum coordinator 5050 1000000000 500000000

2. **Iniciar o Worker com afinidade no Windows (Windows PC 2):**
   Abra o terminal na pasta compilada e execute:

   java --enable-native-access=ALL-UNNAMED DistributedSquareSum worker IP_DO_COORDINATOR 5050 4 true
   
