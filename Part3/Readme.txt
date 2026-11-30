RAD Sem01_2627 - SaigonBite - Team G12 - Part 3 (Sprint 2)
Student: Le Duy Hai Dang (523H0009), one-member team approved by the lecturer
Main use cases: UC1 Place an order, UC2 Deliver an order, UC3 Manage hubs and kitchen capacity,
                UC4 Produce management reports

Files in this submission
  TeamG12_BRS_SRS_for_SaigonBite.pdf    report, sections I to V (IV and V are new in Sprint 2)
  TeamG12_BRS_SRS_for_SaigonBite.docx   the same report in Word
  TeamG12_Presentation_for_SaigonBite.pptx   slides for the Part 3 review (Sprint 1 slides kept at the end)
  TeamG12_RAD_Team_Workbook.xlsx        Sprint Log (Sprint 2 backlog, stand-ups, burndown, review and retro, tests)

Links
  GitHub repository:       https://github.com/aiden956/saigon-bite
  Tagged release:          https://github.com/aiden956/saigon-bite/releases/tag/v0.3.0-sprint2
  Source of the models:    https://github.com/aiden956/saigon-bite/tree/v0.3.0-sprint2/models  (PlantUML .puml)
  Interactive prototype:   working web application (run locally at http://localhost:8080; see below)
  Video:                   will be submitted with the Final (Sprint 3) package (TeamG12_Project_for_SaigonBite.mp4)

Run the system (needs JDK 21 or newer)
  git clone https://github.com/aiden956/saigon-bite.git
  cd saigon-bite && git checkout v0.3.0-sprint2 && cd ofdh-app
  ./mvnw spring-boot:run        (Windows: mvnw.cmd spring-boot:run)
  open http://localhost:8080 and choose an account (customer, kitchen, shipper, admin, manager)

Run the tests (T-01 to T-17 and more, 29 tests)
  ./mvnw test

PostgreSQL 16 instead of the built-in H2 database: see ofdh-app/README.md, section 3.
