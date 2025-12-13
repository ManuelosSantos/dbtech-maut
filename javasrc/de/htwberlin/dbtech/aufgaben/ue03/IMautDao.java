package de.htwberlin.dbtech.aufgaben.ue03;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;

public interface IMautDao {
    void setConnection(Connection connection);

    boolean isFahrzeugImAutomatikverfahren(String kennzeichen) throws SQLException;
    boolean isFahrzeugImManuellenVerfahren(String kennzeichen) throws SQLException;
    int getFahrzeugAchsen(String kennzeichen) throws SQLException;
    int getGebuchteAchsen(String kennzeichen, int mautAbschnitt) throws SQLException;
    BigDecimal getAbschnittLaengeInMeter(int mautAbschnitt) throws SQLException;
    BigDecimal getKostenProKm(String kennzeichen, int achszahl) throws SQLException;
    void speichereMauterhebung(int mautAbschnitt, String kennzeichen, int achszahl, BigDecimal betrag) throws SQLException;
    boolean hatOffeneBuchung(String kennzeichen, int mautAbschnitt) throws SQLException;
    void schliesseBuchung(String kennzeichen, int mautAbschnitt) throws SQLException;
}
