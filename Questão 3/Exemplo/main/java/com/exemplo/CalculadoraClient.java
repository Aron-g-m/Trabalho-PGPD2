package com.exemplo.calculadora;

import io.grpc.Server;
import io.grpc.ServerBuilder;
import io.grpc.Status;
import io.grpc.stub.StreamObserver;

public class CalculadoraClient {
    static class CalculadoraImpl extends CalculadoraGrpc.CalculadoraImplBase {
        @Override
        public void calcular(OperacaoRequest req, StreamObserver<OperacaoResponse> responseObserver) {
            double a = req.getA();
            double b = req.getB();
            double resultado;

            switch (req.getOperacao()) {
                case SOMA -> resultado = a + b;
                case SUBTRACAO -> resultado = a - b;
                case MULTIPLICACAO -> resultado = a * b;
                case DIVISAO -> {
                    if (b == 0) {
                        responseObserver.onError(Status.INVALID_ARGUMENT
                                .withDescription("Divisão por zero não é permitida")
                                .asRuntimeException());
                        return;
                    }
                    resultado = a / b;
                }
                default -> {
                    responseObserver.onError(Status.INVALID_ARGUMENT
                            .withDescription("Operação desconhecida")
                            .asRuntimeException());
                    return;
                }
            }

            responseObserver.onNext(OperacaoResponse.newBuilder().setResultado(resultado).build());
            responseObserver.onCompleted();
        }
    }

    public static void main(String[] args) throws Exception {
        int porta = 50051;
        Server server = ServerBuilder.forPort(porta)
                .addService(new CalculadoraImpl())
                .build()
                .start();

        System.out.println("Servidor gRPC rodando na porta " + porta);

        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            System.out.println("Encerrando servidor...");
            server.shutdown();
        }));

        server.awaitTermination();
    }
}
