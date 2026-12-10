RAD Sem01_2627 - SaigonBite Online Food Delivery Hub Platform (OFDH)
Final Submission (Sprint 3) - Team G12
Student: Le Duy Hai Dang (523H0009), approved one-member team
Main use cases: UC1 Place an order, UC2 Deliver an order,
                UC3 Manage hubs and kitchen capacity, UC4 Produce management reports
Support flows:  S1 Kitchen queue & dish availability, S2 Registration/Addresses & Admin CRUD,
                S3 Cancellation, complaints & Office Support refunds, S4 90-day archiving

================================================================================
FILES IN THIS FINAL SUBMISSION PACKAGE
================================================================================
  TeamG12_BRS_SRS_for_SaigonBite.pdf          Complete report with PDF bookmarks
                                              (Executive Summary, I to V, Conclusions,
                                              References, Appendix 1-5)
  TeamG12_BRS_SRS_for_SaigonBite.docx         Editable Word source of the complete report
  TeamG12_Presentation_for_SaigonBite.pptx    Merged Final PowerPoint (50 slides:
                                              Final Sprint 3 & Best UC1 showcase +
                                              Part 1 Proposal + Part 2 + Part 3)
  TeamG12_RAD_Team_Workbook.xlsx              Final Sprint Log (all 3 sprints / 6 iterations
                                              updated: 55/55 story points, burndown, tests,
                                              commits, AI Usage Log)
  TeamG12_MarkingSheet.xlsx                   Completed Student Self-Assessment Marking Sheet
  TeamG12_Contribution_Statement.pdf          Standalone one-page Contribution Statement (signed)
  TeamG12_Video_Transcript.txt                Verbatim English transcript for the ~15-minute
                                              final walkthrough video (Best Use Case: UC1)
  TeamG12_Project_for_SaigonBite.mp4          Final ~14-minute video (13:46, 1280x720, burned-in
                                              English subtitles)
  TeamG12_Project_for_SaigonBite.srt          Synchronized SRT subtitle file for the final video
  Readme.txt                                  This file

================================================================================
PROJECT LINKS
================================================================================
  GitHub repository:        https://github.com/aiden956/saigon-bite
  Final tagged release:     https://github.com/aiden956/saigon-bite/releases/tag/v1.0.0-final
  Sprint 2 tagged release:  https://github.com/aiden956/saigon-bite/releases/tag/v0.3.0-sprint2
  Model source files:       https://github.com/aiden956/saigon-bite/tree/v1.0.0-final/models
                            (PlantUML .puml sources & rendered .png diagrams for Business,
                             Analysis, UC1-UC4 Design, ERD, Package, Deployment, Sketches & Wireframes)
  Interactive prototype:    Full working Spring Boot web application (http://localhost:8080)
  Figma link (optional):    [N/A - interactive prototype implemented directly as working web app;
                             replace with Figma URL if uploaded]
  Final video link:         https://drive.google.com/file/d/16OnjTlkYmm5pYBJgEgXH30PNYxSOHQ5K/view?usp=sharing

================================================================================
HOW TO RUN THE SYSTEM (REQUIRES JDK 21 OR NEWER)
================================================================================
  git clone https://github.com/aiden956/saigon-bite.git
  cd saigon-bite && git checkout v1.0.0-final && cd ofdh-app
  ./mvnw spring-boot:run        (Windows: mvnw.cmd spring-boot:run)

  Open http://localhost:8080 to browse the public storefront (28 dishes across 6 brands)
  and build a cart, register a new account at /register, or sign in at /login.

  Default database: persistent file-backed H2 in ./data/saigonbite (initialized automatically
  on first run; all orders, accounts, and catalog changes persist across restarts).

  Seeded accounts (common password: SaigonBite123!):
    Customer (Local):    minhanh@example.test        -> /customer/order
    Customer (Tourist):  emma.wilson@example.test    -> /customer/order
    Kitchen (Q1 Hub):    kitchen.q1@saigonbite.test  -> /kitchen
    Shipper:             shipper.hung@saigonbite.test -> /shipper
    Office Support:      office@saigonbite.test      -> /office
    Admin:               admin@saigonbite.test       -> /admin/hubs
    Manager:             manager@saigonbite.test     -> /manager/reports

================================================================================
HOW TO RUN ALL 46 AUTOMATED TESTS
================================================================================
  cd ofdh-app
  ./mvnw test

  Test suites (46/46 passing):
    - UC1PlaceOrderTests (T-01 to T-06, idempotency, price snapshots, quiet hub, vouchers)
    - UC2DeliverOrderTests (T-07 to T-10, T-17, concurrency claim lock, COD discrepancy)
    - UC3ManageHubsTests (T-11 to T-13, hub capacity & archive guards)
    - UC4ReportTests (T-14 to T-16, sales, workload, delivery performance & CSV export)
    - WebAndIntegrationTests (IT-01 cross-UC scenario, NFR2 role checks, page rendering)
    - DomainUnitTests (pricing policy, voucher rules, state machines)
    - AuthAndRegistrationTests (11 tests: BCrypt, CSRF, 403, Local/Tourist registration)
    - Sprint3RealAppTests (6 E2E tests: storefront, S2 CRUD, S3 Office/Refunds, S4 Archiving, Live API)

  PostgreSQL 16 deployment: see ofdh-app/README.md (section 3).
