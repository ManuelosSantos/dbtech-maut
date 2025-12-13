package de.htwberlin.dbtech.aufgaben.ue03;

import de.htwberlin.dbtech.exceptions.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Connection;
import java.sql.SQLException;

public class MautServiceImplDao implements IMautService {
    private static final Logger L = LoggerFactory.getLogger(MautServiceImplDao.class);
    private final IMautDao dao;

    public MautServiceImplDao(IMautDao dao) {
        this.dao = dao;
    }

    @Override
    public void setConnection(Connection connection) {
        dao.setConnection(connection);
    }

    @Override
    public void berechneMaut(int mautAbschnitt, int achszahl, String kennzeichen)
            throws UnkownVehicleException, InvalidVehicleDataException, AlreadyCruisedException {
        L.info("berechneMaut: abschnitt={}, achsen={}, kennzeichen={}", mautAbschnitt, achszahl, kennzeichen);
        try {
            boolean istAutomatik = dao.isFahrzeugImAutomatikverfahren(kennzeichen);
            boolean istManuell = dao.isFahrzeugImManuellenVerfahren(kennzeichen);

            if (!istAutomatik && !istManuell) {
                throw new UnkownVehicleException("Fahrzeug nicht gefunden");
            }

            if (istAutomatik) {
                int echteAchsen = dao.getFahrzeugAchsen(kennzeichen);
                if (echteAchsen < achszahl) {
                    throw new InvalidVehicleDataException("Achsenzahl passt nicht");
                }
            } else {
                int gebuchteAchsen = dao.getGebuchteAchsen(kennzeichen, mautAbschnitt);
                if (gebuchteAchsen == -1) {
                    throw new InvalidVehicleDataException("Keine Buchung gefunden");
                }
                if (gebuchteAchsen != achszahl && !(achszahl >= 5 && gebuchteAchsen >= 5)) {
                    throw new InvalidVehicleDataException("Achszahl stimmt nicht überein");
                }
            }

            if (istAutomatik) {
                BigDecimal laenge = dao.getAbschnittLaengeInMeter(mautAbschnitt);
                BigDecimal kostenProKm = dao.getKostenProKm(kennzeichen, achszahl);
                BigDecimal laengeKm = laenge.divide(new BigDecimal(1000), 10, RoundingMode.HALF_UP);
                BigDecimal kosten = kostenProKm.divide(new BigDecimal(100), 10, RoundingMode.HALF_UP)
                        .multiply(laengeKm).setScale(2, RoundingMode.HALF_UP);
                dao.speichereMauterhebung(mautAbschnitt, kennzeichen, achszahl, kosten);
            } else {
                if (!dao.hatOffeneBuchung(kennzeichen, mautAbschnitt)) {
                    throw new AlreadyCruisedException("Strecke bereits befahren");
                }
                dao.schliesseBuchung(kennzeichen, mautAbschnitt);
            }
        } catch (SQLException e) {
            throw new DataException(e);
        }
    }
}
