# Übung 3 - DAO-Implementierung

## Architekturmuster
Table Data Gateway (TDG)

## Komponenten
- **Interface:** `IMautDao`
- **Gateway:** `MautDaoImpl`
- **Service:** `MautServiceImplDao`

## Architektur
MautServiceImplDao (Business-Logik)
↓
IMautDao (Interface)
↓
MautDaoImpl (Table Data Gateway)
↓
Datenbank