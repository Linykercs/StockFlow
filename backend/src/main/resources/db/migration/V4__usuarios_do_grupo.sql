-- Usuários do grupo para entrar pelo "Entrar com Google".
-- A senha é o hash de um valor aleatório que ninguém guardou: esses usuários só entram pelo Google,
-- e o código do autenticador continua obrigatório.
-- Se o e-mail já existir, só garante que está ativo.
INSERT INTO usuarios (nome, email, senha_hash, perfil, setor) VALUES
    ('Linyker Mendes', 'linykermc@unipam.edu.br',        '$2a$10$YYBqlHSLig/oQ/x38PNJm.NEH3OHL0GSFIrl17Cn.28EiqjVeRUfa', 'ADMINISTRADOR', NULL),
    ('Cauã Duarte',    'cauaparecidogg@gmail.com',       '$2a$10$2symapkCA9nY7cupKFj7eO7Rti3yc3XoFCsA1yK0MmdVkktSww7Ji', 'GERENTE',       'Estoque'),
    ('Amanda Moniele', 'amandamonielesilva02@gmail.com', '$2a$10$4fRvH.gI8VOTiicddoaBnuAzs7Q74BMAI8M3dDMmmVD/mL//0F8ni', 'GERENTE',       'Estoque')
ON CONFLICT (email) DO UPDATE SET ativo = TRUE;
