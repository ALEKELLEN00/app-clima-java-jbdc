package org.example.model;

import com.google.gson.Gson;
import org.example.model.dao.HistoricoDAO;
import org.example.model.model.DadosClima;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.Scanner;
import java.util.List;
import java.util.ArrayList;

public class ConsultaClima {

    private static final String OWM_API_KEY = "51b45ad68b82d00d03b3073586ae00b0";
    private static final String OWM_BASE_URL = "https://api.openweathermap.org/data/2.5/weather?";

    private static final String VIACEP_BASE_URL = "https://viacep.com.br/ws/";
    private static final String OPEN_METEO_GEO_BASE_URL = "https://geocoding-api.open-meteo.com/v1/search?";

    private record Coordenadas(double lat, double lon, String nomeLocal) {
    }

    public record ViaCepResponse(
            String cep,
            String logradouro,
            String bairro,
            String localidade, // Cidade
            String uf,         // Estado
            boolean erro
    ) {
    }

    public record OpenMeteoResult(
            double latitude,
            double longitude,
            String name // Nome do local encontrado
    ) {
    }

    public record OpenMeteoGeoResponse(OpenMeteoResult[] results) {
    }

    public static void main(String[] args) {
        Scanner scanner = new Scanner(System.in);
        System.out.println("☀️ Previsão do Tempo Global 🌎");
        System.out.println("------------------------------------");
        System.out.print("Digite o nome da cidade ou CEP (8 dígitos): ");
        String entrada = scanner.nextLine().trim();

        if (entrada.isEmpty()) {
            System.err.println("❌ Erro: A entrada não pode ser vazia.");
            return;
        }

        System.out.println("⏳ Estado de Carregamento: Buscando dados...");

        try {
            String queryParam = null;
            List<Coordenadas> coordenadasList = obterCoordenadas(entrada);


            if (!coordenadasList.isEmpty()) {

                Coordenadas c = coordenadasList.get(0);
                queryParam = String.format("lat=%.4f&lon=%.4f", c.lat(), c.lon());

                System.out.println("\n✅ ** LOCAIS ENCONTRADOS **");

                for (int i = 0; i < coordenadasList.size(); i++) {
                    Coordenadas coord = coordenadasList.get(i);

                    System.out.printf("  [%d] %s (Lat: %.2f, Lon: %.2f)\n", i + 1, c.nomeLocal(), c.lat(), c.lon());
                }

                System.out.printf("\n➡️ Usando o primeiro resultado: %s para buscar o clima...\n", c.nomeLocal());

            } else if (!entrada.matches("\\d{8}")) {
                // Fallback: Se a geocodificação falhou e não era um CEP, tenta o nome da cidade direto no OWM.
                String cidadeCodificada = URLEncoder.encode(entrada, StandardCharsets.UTF_8);
                queryParam = "q=" + cidadeCodificada;
                System.out.println("🔍 Falha na geocodificação. Tentando buscar clima diretamente pelo nome da cidade...");
            } else {
                // Se era um CEP e falhou em todas as etapas
                System.err.println("❌ Erro: Não foi possível obter as coordenadas para o CEP/Cidade informado.");
                return;
            }

            if (queryParam == null) {
                System.err.println("❌ Erro interno: Falha ao construir a query de clima.");
                return;
            }

            fazerRequisicaoClima(queryParam);

        } catch (IOException | InterruptedException e) {
            System.err.println("❌ Erro de Conexão: Falha ao comunicar com a API.");
            // e.printStackTrace(); // Descomente para ver o erro completo
        } catch (Exception e) {
            System.err.println("❌ Erro Inesperado: " + e.getMessage());
        }
    }

    private static List<Coordenadas> obterCoordenadas(String entrada) throws IOException, InterruptedException {
        String termoBusca;

        // 1. Tratar como CEP (8 dígitos)
        if (entrada.matches("\\d{8}")) {
            System.out.println("🔍 Buscando endereço do CEP " + entrada + " via ViaCEP...");

            String viaCepUrl = VIACEP_BASE_URL + entrada.replaceAll("[^0-9]", "") + "/json/";
            String jsonViaCep = fazerChamadaHttp(viaCepUrl);

            Gson gson = new Gson();
            ViaCepResponse endereco = gson.fromJson(jsonViaCep, ViaCepResponse.class);

            if (endereco == null || endereco.erro()) {
                System.err.println("⚠️ ViaCEP não encontrou o CEP (" + entrada + ") ou formato de resposta inválido.");
                return new ArrayList<>(); // Retorna lista vazia
            }

            // Correção de lógica: Usar apenas a Localidade + País
            termoBusca = endereco.localidade() + ", Brasil";
            System.out.println("🔄 Endereço obtido: " + endereco.localidade() + ". Buscando Lat/Lon com Open-Meteo usando termo: " + termoBusca);
        } else {
            // 2. Tratar como Nome de Cidade
            termoBusca = entrada;
            System.out.println("🔍 Buscando coordenadas da cidade " + entrada + " via Open-Meteo Geocoding...");
        }
        String queryBuscaCodificada = URLEncoder.encode(termoBusca, StandardCharsets.UTF_8);
        return buscarLatLonOpenMeteo(queryBuscaCodificada);
    }

    private static List<Coordenadas> buscarLatLonOpenMeteo(String queryBuscaCodificada) throws
            IOException, InterruptedException {

        List<Coordenadas> resultados = new ArrayList<>();

        // Removemos o count=1 para buscar todos os resultados possíveis (máx. 100 por padrão)
        String geoUrl = OPEN_METEO_GEO_BASE_URL + "name=" + queryBuscaCodificada + "&language=pt";

        String jsonOpenMeteo = fazerChamadaHttp(geoUrl);

        Gson gson = new Gson();
        OpenMeteoGeoResponse geoData = gson.fromJson(jsonOpenMeteo, OpenMeteoGeoResponse.class);

        if (geoData != null && geoData.results() != null && geoData.results().length > 0) {

            for (OpenMeteoResult result : geoData.results()) {
                resultados.add(new Coordenadas(result.latitude(), result.longitude(), result.name()));
            }
        }

        if (resultados.isEmpty()) {
            System.err.println("⚠️ Open-Meteo Geocoding API não encontrou coordenadas para a busca.");
        }
        return resultados;
    }

    private static String fazerChamadaHttp(String fullUrl) throws IOException, InterruptedException {
        HttpClient client = HttpClient.newHttpClient();
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(fullUrl))
                .header("Accept", "application/json")
                .build();

        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());

        if (response.statusCode() != 200) {
            throw new IOException("Erro HTTP (" + response.statusCode() + ") na requisição: " + fullUrl + "\nCorpo da Resposta: " + response.body());
        }
        return response.body();
    }

    private static void fazerRequisicaoClima(String queryParam) throws IOException, InterruptedException {
        // OWM: &units=metric para temperatura em Celsius, &lang=pt_br para idioma
        String fullUrl = OWM_BASE_URL + queryParam + "&appid=" + OWM_API_KEY + "&units=metric&lang=pt_br";

        System.out.println("⏳ Buscando clima final no OpenWeatherMap...");
        String jsonResponse = fazerChamadaHttp(fullUrl);

        if (jsonResponse != null) {
            exibirResultado(jsonResponse);
        } else {
            HttpClient client = HttpClient.newHttpClient();
            HttpRequest request = HttpRequest.newBuilder().uri(URI.create(fullUrl)).build();
            HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());

            if (response.statusCode() == 404) {
                System.err.println("❌ Erro (404): Cidade/Coordenada não encontrada. Verifique a entrada.");
            } else {
                System.err.println("❌ Erro HTTP (" + response.statusCode() + "): Falha na requisição final da API.");
            }
        }
    }

    private static void exibirResultado(String jsonResponse) {
        // Lógica de exibição (mantida)
        Gson gson = new Gson();
        DadosClima dados = gson.fromJson(jsonResponse, DadosClima.class);

        double temperaturaCelsius = dados.main.temperatura;
        Instant instant = Instant.ofEpochSecond(dados.dataHoraAtualizacaoUnix);
        ZoneOffset zoneOffset = ZoneOffset.ofTotalSeconds(dados.timezoneOffset);
        LocalDateTime ldt = LocalDateTime.ofInstant(instant, zoneOffset);
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss");
        String dataHoraFormatada = ldt.format(formatter);
        String condicao = dados.weather.isEmpty() ? "N/A" : dados.weather.get(0).descricao;

        // Exibe os dados
        System.out.println("\n✅ ** PREVISÃO DO TEMPO **");
        System.out.println("------------------------------------");
        System.out.println("🏙️ Cidade: " + dados.nomeCidade);
        System.out.printf("🌡️ Temperatura: %.1f °C\n", temperaturaCelsius);
        System.out.println("☁️ Condição: " + condicao);
        System.out.println("💧 Umidade: " + dados.main.umidade + "%");
        System.out.printf("💨 Vento: %.1f m/s\n", dados.wind.velocidade);
        System.out.println("⏳ Timezone (Offset): UTC" + zoneOffset.getId());
        System.out.println("📅 Atualização: " + dataHoraFormatada + " (" + zoneOffset.getId() + ")");
        System.out.println("------------------------------------");

        HistoricoDAO dao = new HistoricoDAO();
        dao.salvarConsulta(dados, condicao);
    }
}