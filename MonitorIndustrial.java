import com.sun.net.httpserver.HttpServer;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpExchange;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.util.Random;

public class MonitorIndustrial {

    // Variable flexible: controla cuántos ciclos por segundo procesa el sensor (por defecto 2 para ahorrar CPU)
    static int ciclosPorSegundo = 2; 
    static double temperaturaCaldera = 85.0;

    public static void main(String[] args) throws IOException {
        // 1. HILO DE PROCESAMIENTO CONTROLADO (Simula lectura de sensores en Daabon/Banapalma)
        Thread hiloSensor = new Thread(() -> {
            Random random = new Random();
            while (true) {
                long inicio = System.currentTimeMillis();

                // Simulamos variación de temperatura en planta
                temperaturaCaldera = 80.0 + (random.nextDouble() * 15.0);

                // Control flexible de rendimiento (Throttling estilo EPAM)
                int tiempoEspera = 1000 / ciclosPorSegundo;
                long tiempoProceso = System.currentTimeMillis() - inicio;
                long descanso = tiempoEspera - tiempoProceso;

                if (descanso > 0) {
                    try {
                        Thread.sleep(descanso); // Libera el procesador AMD
                    } catch (InterruptedException e) {
                        break;
                    }
                }
            }
        });
        hiloSensor.setDaemon(true);
        hiloSensor.start();

        // 2. SERVIDOR WEB NATIVO EN EL PUERTO 8080
        HttpServer servidor = HttpServer.create(new InetSocketAddress(8080), 0);
        servidor.createContext("/", new ControladorWeb());
        servidor.setExecutor(null);
        servidor.start();

        System.out.println("====================================================");
        System.out.println(" SERVIDOR WEB INICIADO EN: http://localhost:8080");
        System.out.println(" Presiona Ctrl + C en esta ventana para detenerlo.");
        System.out.println("====================================================");
    }

    // 3. RESPUESTA HTML Y CONTROL DE PARÁMETROS WEB
    static class ControladorWeb implements HttpHandler {
        @Override
        public void handle(HttpExchange intercambio) throws IOException {
            // Revisamos si el usuario cambió la velocidad desde la URL (ej: /?ciclos=30)
            String consulta = intercambio.getRequestURI().getQuery();
            if (consulta != null && consulta.startsWith("ciclos=")) {
                try {
                    int nuevoValor = Integer.parseInt(consulta.split("=")[1]);
                    if (nuevoValor >= 1 && nuevoValor <= 60) {
                        ciclosPorSegundo = nuevoValor;
                    }
                } catch (NumberFormatException ignored) {}
            }

            // Construimos la interfaz web (HTML + CSS ligero)
            String html = "<!DOCTYPE html><html lang='es'><head><meta charset='UTF-8'>"
                + "<meta http-equiv='refresh' content='1'>" // Refresca la vista cada 1 segundo
                + "<title>Monitor Planta - ADSO</title>"
                + "<style>body{font-family:Arial;background:#121212;color:#eee;text-align:center;padding:40px;}"
                + ".card{background:#1e1e1e;padding:25px;border-radius:10px;max-width:450px;margin:auto;border:1px solid #333;}"
                + ".temp{font-size:42px;color:#00e676;font-weight:bold;}"
                + "a{display:inline-block;margin:10px;padding:10px 15px;background:#0288d1;color:white;text-decoration:none;border-radius:5px;}"
                + "</style></head><body>"
                + "<div class='card'>"
                + "<h2>Monitor de Caldera (Agroindustria)</h2>"
                + "<p>Temperatura actual:</p>"
                + "<div class='temp'>" + String.format("%.2f", temperaturaCaldera) + " °C</div>"
                + "<p>Rendimiento del motor Java: <b>" + ciclosPorSegundo + " ciclos/seg</b></p>"
                + "<p>Ajustar carga de CPU:</p>"
                + "<a href='/?ciclos=1'>Modo Ahorro (1 Hz)</a>"
                + "<a href='/?ciclos=30'>Modo Normal (30 Hz)</a>"
                + "</div></body></html>";

            byte[] respuesta = html.getBytes("UTF-8");
            intercambio.getResponseHeaders().set("Content-Type", "text/html; charset=UTF-8");
            intercambio.sendResponseHeaders(200, respuesta.length);
            OutputStream os = intercambio.getResponseBody();
            os.write(respuesta);
            os.close();
        }
    }
}
