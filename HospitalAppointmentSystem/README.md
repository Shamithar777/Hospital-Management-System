# HAMS 3.0 – Enterprise Hospital Management & Appointment Intelligence System

Java 21 Swing enterprise desktop application built with Maven, FlatLaf 3.5.4, JDBC (MySQL 8 with automatic H2 MySQL-mode fallback), HikariCP, JFreeChart 1.5.5, Apache PDFBox 3.0.3, Apache POI 5.3.0, ZXing 3.5.3, jBCrypt 0.4, SLF4J/Logback, and JUnit 5.

## What's New in HAMS 3.0
- **Centralized Design System (`hospital.ui.theme`):** `DesignTokens` (Dark Navy `#0B1120` / `#111C30` / `#17243A` + Teal `#14B8A6` / Cyan `#38BDF8`, plus Light Theme `#F5F7FB` / `#FFFFFF` / `#0D9488`), `AppIcons` (Lucide-style 2D vector icons), and `ChartStyler` for themed JFreeChart plots.
- **Reusable Component Library (`hospital.ui.components`):** `ModernButton`, `ModernTextField`, `SearchField`, `ModernComboBox`, `ModernCard`, `StatCard`, `StatusBadge`, `ModernTable` (alternating rows, pill badges, sorting, pagination, context menus, empty/loading overlays), `PageHeader`, `ModernDialog`, `LoadingPanel`, `EmptyStatePanel`, and `NotificationPanel`.
- **Enterprise Application Shell:** Collapsible `SidebarNavigation` (grouped modules, active indicator, tooltips), `TopNavigationBar` (breadcrumbs, async global search `Ctrl+K`, notification popover, user profile menu, Dark/Light theme switcher), and `F5` refresh.
- **Upgraded Dashboard:** 10 KPI `StatCard`s, 6 JFreeChart analytics visualizations (Department, Status, 14-Day Trend, Revenue Analytics, Patient Registrations, Doctor Workload), Recent Appointments, Today's Active Queue, and Recent Notifications.
- **100% Non-Blocking UI:** All database reads and writes execute off the Swing EDT via `SwingWorker`.

## Demo Credentials (Fictional Seed Data)
| Role | Username | Password |
|---|---|---|
| Super Admin | `superadmin` | `super123` |
| Admin | `admin` | `admin123` |
| Receptionist | `reception1` | `recep123` |
| Doctor | `dr.anita` | `doctor123` |
| Patient | `patient1` | `patient123` |

## Build, Test & Run
```powershell
mvn clean test
mvn package
java -jar target/hams-2.0.jar
```
Or double-click `run.bat` (or the **Hospital Appointment System** Desktop shortcut).
