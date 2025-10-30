package org.example.model.dao;

import org.example.model.model.DadosClima;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Statement;

public class HistoricoDAO {
    // Caminho para o arquivo do banco de dados SQLite
    private static final String DB_NAME = "previsaodotempo";

    private static final String DB_URL_OPERACIONAL = "jdbc:postgresql://localhost:5432/" + DB_NAME;


    private static final String USUARIO = "postgres";
    private static final String SENHA = "310509";

    public HistoricoDAO() {
        //verificarECriarBancoDeDados();
        criarTabela();
    }

    private Connection conectar() throws SQLException {
        return DriverManager.getConnection(DB_URL_OPERACIONAL, USUARIO, SENHA);
    }


    private void criarTabela() {
        String sql = "CREATE TABLE IF NOT EXISTS historico_clima (" +
                "id SERIAL PRIMARY KEY," +
                "nome_cidade VARCHAR(255) NOT NULL," +
                "temperatura REAL," +
                "condicao VARCHAR(255)," +
                "umidade INTEGER," +
                "velocidade_vento REAL," +
                "data_consulta TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP" +
                ");";
        try (Connection conn = conectar();
             Statement stmt = conn.createStatement()) {
            stmt.execute(sql);
            System.out.println("Tabela 'historico_clima' verificada/criada.");
        } catch (SQLException e) {
            System.err.println("❌ Erro ao inicializar a tabela. Verifique se o DB 'previsaodotempo' existe e a conexão está ativa: " + e.getMessage());
        }
    }

    public void salvarConsulta(DadosClima dados, String condicao) {
        String sql = "INSERT INTO historico_clima (" +
                "nome_cidade, temperatura, condicao, umidade, velocidade_vento" +
                ") VALUES (?, ?, ?, ?, ?)";

        try (Connection conn = conectar();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setString(1, dados.nomeCidade);
            stmt.setDouble(2, dados.main.temperatura);
            stmt.setString(3, condicao);
            stmt.setInt(4, dados.main.umidade);
            stmt.setDouble(5, dados.wind.velocidade);

            stmt.executeUpdate();
            System.out.println("💾 Consulta salva no histórico (JDBC).");

        } catch (SQLException e) {
            System.err.println("❌ Erro ao salvar no histórico (JDBC). Verifique a conexão e os dados inseridos:: " + e.getMessage());
        }
    }
}