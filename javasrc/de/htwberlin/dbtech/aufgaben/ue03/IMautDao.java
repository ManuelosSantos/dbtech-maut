// Java
package de.htwberlin.dbtech.aufgaben.ue03;

import java.sql.Connection;
import java.sql.SQLException;

public interface IMautDao {
    Long findVehicleIdByKennzeichen(String kennzeichen) throws SQLException;
    int getAchsen(long vehicleId) throws SQLException;
    int getGewicht(long vehicleId) throws SQLException;
    boolean hasAlreadyCruised(long vehicleId, int abschnittId) throws SQLException;
    int calculateTariff(int abschnittId, int achsen, int gewicht, String kennzeichen) throws SQLException;
    void persistCharge(long vehicleId, int abschnittId, int amount) throws SQLException;
    void markAsCruised(long vehicleId, int abschnittId) throws SQLException;
    void setConnection(Connection connection);
}