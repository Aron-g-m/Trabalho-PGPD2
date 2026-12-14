package com.exemplo.calculadora;

import io.grpc.Server;
import io.grpc.ServerBuilder;
import io.grpc.Status;
import io.grpc.stub.StreamObserver;

import java.io.IOException;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;

public class CalculadoraServer {

    private static final Logger LOG = Logger.getLogger(CalculadoraServer.class.getName());
    private static final int PORTA_PADRAO = 50051;

    private final int porta;
    private Server server;

    public CalculadoraServer(int porta) {
        this.porta = porta;
    }

    public void iniciar() throws IOException {
        server = ServerBuilder.forPort(porta)
                .addService(new CalculadoraServiceImpl())
                .build()
                .start();

        LOG.info("Servidor gRPC rodando na porta " + porta);

        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            LOG.info("Sinal de encerramento recebido, desligando servidor...");
            try {
                CalculadoraServer.this.parar();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            LOG.info("Servidor encerrado.");
        }, "shutdown-hook"));
    }

    public void parar() throws InterruptedException {
        if (server == null) {
            return;
        }
        server.shutdown();
        if (!server.awaitTermination(30, TimeUnit.SECONDS)) {
            LOG.warning("Chamadas em andamento não terminaram em 30s; forçando encerramento.");
            server.shutdownNow();
            server.awaitTermination(5, TimeUnit.SECONDS);
        }
    }

    public void aguardarEncerramento() throws InterruptedException {
        if (server != null) {
            server.awaitTermination();
        }
    }

    /** Implementação do serviço Calculadora. */
    static class CalculadoraServiceImpl extends CalculadoraGrpc.CalculadoraImplBase {

        @Override
        public void calcular(OperacaoRequest req, StreamObserver<OperacaoResponse> responseObserver) {
            final double a = req.getA();
            final double b = req.getB();
            final double resultado;

            switch (req.getOperacao()) {
                case SOMA -> resultado = a + b;
                case SUBTRACAO -> resultado = a - b;
                case MULTIPLICACAO -> resultado = a * b;
                case DIVISAO -> {
                    if (b == 0) {
                        erro(responseObserver, "Divisão por zero não é permitida");
                        return;
                    }
                    resultado = a / b;
                }
                default -> {
                    erro(responseObserver, "Operação desconhecida: " + req.getOperacao());
                    return;
                }
            }

            LOG.log(Level.FINE, "{0} {1} {2} = {3}",
                    new Object[]{a, req.getOperacao(), b, resultado});

            responseObserver.onNext(OperacaoResponse.newBuilder().setResultado(resultado).build());
            responseObserver.onCompleted();
        }

        private static void erro(StreamObserver<?> observer, String descricao) {
            observer.onError(Status.INVALID_ARGUMENT
                    .withDescription(descricao)
                    .asRuntimeException());
        }
    }

    public static void main(String[] args) throws Exception {
        int porta = args.length > 0 ? Integer.parseInt(args[0]) : PORTA_PADRAO;

        CalculadoraServer servidor = new CalculadoraServer(porta);
        servidor.iniciar();
        servidor.aguardarEncerramento();
    }
}