-- Somente para o teste end-to-end (perfil e2e, banco H2 em memória). Senha: Admin123!
INSERT INTO app_users (id, nome, cpf, email, password, role, bloqueado)
VALUES ('00000000-0000-0000-0000-00000000e2e0', 'Dona E2E', '99999999999', 'dona@e2e.test',
        '$2a$10$LYyNp8lA7FAnyV6Wks3Ze.pCoBevFdeseNFMmRTvJ/x73iERV8wU.', 'DONA', FALSE);
