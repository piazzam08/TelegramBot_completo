package com.scuola.telegram.Dati;

import com.scuola.telegram.ASteven.WikiPage;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

import static java.lang.IO.println;

public class Database {
    private static Database instance;
    private Connection connection;
    private static final String DB_URL = "jdbc:sqlite:src/main/java/com/scuola/telegram/Dati/database.db";
    private Database() throws SQLException {
        connection = DriverManager.getConnection(DB_URL);
        println("Connessione Database");
    }
    public boolean esegui(String query, Object... parametri) {
        if (!isConnectionReady()) return false;
        try (PreparedStatement statement = connection.prepareStatement(query)) {
            for (int i = 0; i < parametri.length; i++) statement.setObject(i + 1, parametri[i]);
            statement.executeUpdate();
            return true;
        } catch (SQLException e) {
            System.err.println("Errore in query: " + query);
            return false;
        }
    }
    public List<String[]> leggi(String query, Object... parametri) {
        List<String[]> righe = new ArrayList<>();
        if (!isConnectionReady()) return righe;
        try (PreparedStatement statement = connection.prepareStatement(query)) {
            for (int i = 0; i < parametri.length; i++) statement.setObject(i + 1, parametri[i]);
            try (ResultSet rs = statement.executeQuery()) {
                int colonne = rs.getMetaData().getColumnCount();
                while (rs.next()) {
                    String[] riga = new String[colonne];
                    for (int i = 0; i < colonne; i++) {
                        String valore = rs.getString(i + 1);
                        riga[i] = valore != null ? valore : "";
                    }
                    righe.add(riga);
                }
            }
        } catch (SQLException e) {
            System.err.println("Errore in query: " + query);
        }
        return righe;
    }
    public static Database getInstance() throws SQLException {
        if (instance == null) {
            instance = new Database();
        }
        return instance;
    }
    private boolean isConnectionReady() {
        try{
            if(connection ==null || !connection.isValid(5)){
                println("Connessione Database invalida o assente");
                return false;
            }
            return true;
        } catch (SQLException e) {
            throw new RuntimeException(e);
        }
    }
    public boolean registraUtenti(long telegram_id,String username ,String nome) {
        if(!isConnectionReady()){ return false;}
        String query = """
                INSERT INTO utenti (telegram_id,username,nome) 
                VALUES (?,?,?)
                ON CONFLICT (telegram_id) DO UPDATE SET 
                username=excluded.username,
                nome=excluded.nome
                """;
        try(PreparedStatement statement = connection.prepareStatement(query)){
            statement.setLong(1, telegram_id);
            statement.setString(2, username);
            statement.setString(3, nome);
            statement.executeUpdate();
            return true;
        } catch (SQLException e) {
            System.err.println("Error in query: " + query);
            return false;
        }
    }
    public boolean salvaDatoApi(WikiPage page) {
        if (!isConnectionReady() || page == null) return false;

        String estratto = page.extract() != null ? page.extract().trim() : "";
        String imgUrl = (page.thumbnail() != null) ? page.thumbnail().source() : null;

        String query = """
                INSERT INTO gemme(page_id, nome, estratto, immagine_url, ricerche)
                VALUES (?, ?, ?, ?, 1)
                ON CONFLICT(nome) DO UPDATE SET
                    page_id = excluded.page_id,
                    estratto = excluded.estratto,
                    immagine_url = excluded.immagine_url,
                    ricerche = gemme.ricerche + 1
                """;

        try (PreparedStatement statement = connection.prepareStatement(query)) {
            statement.setInt(1, page.pageid());
            statement.setString(2, page.title());
            statement.setString(3, estratto);
            statement.setString(4, imgUrl);
            statement.executeUpdate();
            return true;
        } catch (SQLException e) {
            System.err.println("Error in query: " + query);
            return false;
        }

    }
    public boolean RegistraComando(long telegram_id, String comando) {
        if (!isConnectionReady()) return false;
        String query ="INSERT INTO log_comandi (telegram_id, comando)" +
                "VALUES (?, ?)";
        try(PreparedStatement statement = connection.prepareStatement(query)){
            statement.setLong(1, telegram_id);
            statement.setString(2, comando);
            statement.executeUpdate();
            return true;
        } catch (SQLException e) {
            System.err.println("Errore in query: " + query);
            return false;
        }
    }
    public String getTopGemme(int limit) {
        StringBuilder result = new StringBuilder();
        if (!isConnectionReady()) return null;

        String query = "SELECT nome, ricerche FROM gemme ORDER BY ricerche DESC LIMIT ?";

        try (PreparedStatement statement = connection.prepareStatement(query)) {
            statement.setInt(1, limit);
            try (ResultSet rs = statement.executeQuery()) {
                while (rs.next()) {
                    result.append(rs.getString("nome"))
                            .append(" - ")
                            .append(rs.getInt("ricerche"))
                            .append(" ricerche\n");
                }
            }
        } catch (SQLException e) {
            System.err.println("Error in query: " + query);
            return null;
        }
        return result.toString();
    }
}
