import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicLong;

public class MonitorIndustrial {

    // 'volatile' garantiza que los cambios sean visibles inmediatamente entre todos los hilos
    private static volatile int ciclosPorSegundo = 2;
    private static volatile double temperaturaCaldera = 85.0;
    private static final AtomicLong lecturasTotales = new AtomicLong(0);

    public static void main(String[] args) throws IOException {
        // 1. HILO DE PROCESAMIENTO DE SENSORES
        Thread hiloSensor = new Thread(() -> {
            while (!Thread.currentThread().isInterrupted()) {
                long inicio = System.nanoTime();

                // Simulamos temperatura entre 80.0 °C y 95.0 °C
                temperaturaCaldera = ThreadLocalRandom.current().nextDouble(80.0, 95.0);
                lecturasTotales.incrementAndGet();

                // Control de frecuencia con precisión de nanosegundos
                long tiempoObjetivoNs = 1_000_000_000L / ciclosPorSegundo;
                long tiempoTranscurridoNs = System.nanoTime() - inicio;
                long descansoMs = (tiempoObjetivoNs - tiempoTranscurridoNs) / 1_000_000L;

                if (descansoMs > 0) {
                    try {
                        Thread.sleep(descansoMs);
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                        break;
                    }
                }
            }
        }, "Hilo-Sensor-Caldera");
        
        hiloSensor.setDaemon(true);
        hiloSensor.start();

        // 2. SERVIDOR WEB NATIVO EN PUERTO 8080
        HttpServer servidor = HttpServer.create(new InetSocketAddress(8080), 0);
        servidor.createContext("/", new ControladorWeb());
        servidor.createContext("/api/estado", new ControladorApi());
        servidor.setExecutor(Executors.newFixedThreadPool(2));
        servidor.start();

        // Apagado limpio al presionar Ctrl + C
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            System.out.println("\n[!] Deteniendo servidor web...");
            servidor.stop(0);
        }));

        System.out.println("====================================================");
        System.out.println(" SERVIDOR WEB INICIADO EN: http://localhost:8080");
        System.out.println(" API JSON DISPONIBLE EN:   http://localhost:8080/api/estado");
        System.out.println(" Presiona Ctrl + C para detenerlo.");
        System.out.println("====================================================");
    }

    // 3. API JSON PARA ACTUALIZACIÓN EN TIEMPO REAL SIN PARPADEO
    static class ControladorApi implements HttpHandler {
        @Override
        public void handle(HttpExchange intercambio) throws IOException {
            String consulta = intercambio.getRequestURI().getQuery();
            if (consulta != null && consulta.startsWith("ciclos=")) {
                try {
                    int nuevoValor = Integer.parseInt(consulta.split("=")[1]);
                    if (nuevoValor >= 1 && nuevoValor <= 60) {
                        ciclosPorSegundo = nuevoValor;
                    }
                } catch (NumberFormatException ignored) {}
            }

            // Locale.US asegura que el decimal use punto (85.40) y no coma para que el JSON sea válido
            String json = String.format(Locale.US,
                "{\"temperatura\": %.2f, \"ciclos\": %d, \"lecturas\": %d}",
                temperaturaCaldera, ciclosPorSegundo, lecturasTotales.get()
            );

            enviarRespuesta(intercambio, "application/json; charset=UTF-8", json);
        }
    }

    // 4. INTERFAZ WEB MODERNA (Text Block + Fetch API)
    static class ControladorWeb implements HttpHandler {
        @Override
        public void handle(HttpExchange intercambio) throws IOException {
            String html = """
                <!DOCTYPE html>
                <html lang="es">
                <head>
                    <meta charset="UTF-8">
                    <meta name="viewport" content="width=device-width, initial-scale=1.0">
                    <title>Monitor Planta - ADSO</title>
                    <style>
                        body { font-family: 'Segoe UI', Arial, sans-serif; background: #121212; color: #eee; text-align: center; padding: 40px; }
                        .card { background: #1e1e1e; padding: 30px; border-radius: 12px; max-width: 460px; margin: auto; border: 1px solid #333; box-shadow: 0 8px 20px rgba(0,0,0,0.4); }
                        .temp { font-size: 48px; color: #00e676; font-weight: bold; margin: 15px 0; transition: color 0.3s; }
                        .alerta { color: #ff5252 !important; }
                        .badge { display: inline-block; padding: 4px 10px; border-radius: 20px; font-size: 13px; background: #2c2c2c; margin-bottom: 15px; }
                        button { margin: 8px; padding: 10px 16px; background: #0288d1; color: white; border: none; border-radius: 6px; cursor: pointer; font-size: 14px; }
                        button:hover { background: #0277bd; }
                        .stats { font-size: 14px; color: #aaa; margin-top: 15px; }
                    </style>
                </head>
                <body>
                    <div class="card">
                        <h2>Monitor de Caldera (Agroindustria)</h2>
                        <div id="estado" class="badge">Estado: Normal</div>
                        <p>Temperatura actual:</p>
                        <div id="temp" class="temp">--.-- °C</div>
                        <p>Frecuencia de muestreo (PLC/Sensores): <b id="ciclos">--</b> <b>ciclos/seg</b></p>
                        <p>Modo de adquisición de datos:</p>
                        <button onclick="cambiarCiclos(1)">Monitoreo Estándar (1 Hz)</button>
                        <button onclick="cambiarCiclos(30)">Inspeccion detallada (30 Hz)</button>
                        <button onclick="cambiarCiclos(60)">Diagnostico de falla (60 Hz)</button>
                        <div class="stats">Lecturas procesadas: <span id="lecturas">0</span></div>
                    </div>

                    <script>
                        async function actualizarDatos(url = '/api/estado') {
                            try {
                                const res = await fetch(url);
                                const data = await res.json();
                                
                                const tempEl = document.getElementById('temp');
                                const estadoEl = document.getElementById('estado');
                                
                                tempEl.textContent = data.temperatura.toFixed(2) + ' °C';
                                document.getElementById('ciclos').textContent = data.ciclos;
                                document.getElementById('lecturas').textContent = data.lecturas;

                                if (data.temperatura > 92.0) {
                                    tempEl.classList.add('alerta');
                                    estadoEl.textContent = '⚠ ALERTA: Temperatura Alta';
                                    estadoEl.style.background = '#5c1a1a';
                                } else {
                                    tempEl.classList.remove('alerta');
                                    estadoEl.textContent = 'Estado: Operación Normal';
                                    estadoEl.style.background = '#1b4d2e';
                                }
                            } catch (e) {
                                console.error('Error conectando con el servidor Java', e);
                            }
                        }

                        function cambiarCiclos(hz) {
                            actualizarDatos('/api/estado?ciclos=' + hz);
                        }

                        // Actualiza los datos cada segundo sin recargar toda la página
                        setInterval(() => actualizarDatos(), 1000);
                        actualizarDatos();
                    </script>
                </body>
                </html>
                """;

            enviarRespuesta(intercambio, "text/html; charset=UTF-8", html);
        }
    }

    private static void enviarRespuesta(HttpExchange intercambio, String contentType, String contenido) throws IOException {
        byte[] bytes = contenido.getBytes(StandardCharsets.UTF_8);
        intercambio.getResponseHeaders().set("Content-Type", contentType);
        intercambio.sendResponseHeaders(200, bytes.length);
        try (OutputStream os = intercambio.getResponseBody()) {
            os.write(bytes);
        }
    }
}
