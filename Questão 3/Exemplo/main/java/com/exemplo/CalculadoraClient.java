package com.exemplo.calculadora;

import io.grpc.ManagedChannel;
import io.grpc.ManagedChannelBuilder;
import io.grpc.StatusRuntimeException;

import java.util.concurrent.TimeUnit;

public class CalculadoraClient {

    private final ManagedChannel channel;
    private final CalculadoraGrpc.CalculadoraBlockingStub stub;

    public CalculadoraClient(String host, int porta) {
        this.channel = ManagedChannelBuilder.forAddress(host, porta)
                .usePlaintext()
                .build();
        this.stub = CalculadoraGrpc.newBlockingStub(channel);
    }

    public void calcular(double a, double b, Operacao operacao) {
        enviar(OperacaoRequest.newBuilder()
                .setA(a)
                .setB(b)
                .setOperacao(operacao)
                .build());
    }

    /** Envia um valor numérico de enum arbitrário, útil para testar operações desconhecidas. */
    public void calcularComValorBruto(double a, double b, int valorOperacao) {
        enviar(OperacaoRequest.newBuilder()
                .setA(a)
                .setB(b)
                .setOperacaoValue(valorOperacao)
                .build());
    }

    private void enviar(OperacaoRequest request) {
        String descricao = String.format("%s(%.2f, %.2f)",
                request.getOperacao(), request.getA(), request.getB());
        try {
            OperacaoResponse response = stub
                    .withDeadlineAfter(5, TimeUnit.SECONDS)
                    .calcular(request);
            System.out.printf("%s = %.2f%n", descricao, response.getResultado());
        } catch (StatusRuntimeException e) {
            System.err.printf("%s falhou: %s - %s%n",
                    descricao, e.getStatus().getCode(), e.getStatus().getDescription());
        }
    }

    public void fechar() throws InterruptedException {
        channel.shutdown().awaitTermination(5, TimeUnit.SECONDS);
    }

    public static void main(String[] args) throws Exception {
        CalculadoraClient client = new CalculadoraClient("localhost", 50051);
        try {
            client.calcular(10, 5, Operacao.SOMA);
            client.calcular(10, 5, Operacao.SUBTRACAO);
            client.calcular(10, 5, Operacao.MULTIPLICACAO);
            client.calcular(10, 5, Operacao.DIVISAO);
            client.calcular(10, 0, Operacao.DIVISAO);   // erro esperado: divisão por zero
            client.calcularComValorBruto(10, 5, 99);    // erro esperado: operação desconhecida
        } finally {
            client.fechar();
        }
    }
}