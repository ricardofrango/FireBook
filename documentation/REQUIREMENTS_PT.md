# Requirements - Aplicação de Manutenção de Sistemas de SCIE

**Empresa:** Alarmes 24 - Proteção e Incêndios, Lda.  
**Tecnologia pretendida:** Kotlin Multiplatform  
**Versão do documento:** 2.0  
**Data:** 29-08-2026  
**Estado:** Requisitos funcionais e técnicos para desenvolvimento

## 1. Objetivo

Desenvolver uma aplicação para gerir clientes, instalações e equipamentos de Segurança Contra Incêndio em Edifícios (SCIE), planear e executar manutenções, manter o histórico anual e gerar relatórios em PDF.

A solução deve permitir que, ao iniciar uma manutenção, o técnico recupere automaticamente os dados e resultados da última intervenção do cliente, confirme ou atualize cada equipamento e emita no final o Relatório Individualizado de Manutenção de Extintores segundo o modelo fornecido.

## 2. Âmbito

### 2.1 Equipamentos abrangidos

A aplicação inicial destina-se **exclusivamente à manutenção de extintores segundo a NP 4413**. Carretéis, hidrantes, sinalética, iluminação de emergência, portas corta-fogo, deteção, desenfumagem e outros sistemas SCIE ficam expressamente fora do âmbito desta versão.

A possibilidade de acrescentar outros sistemas deve ser guardada como ideia de evolução futura, a avaliar apenas depois de a aplicação de extintores estar implementada e validada. Esta preparação futura não deve aumentar a complexidade funcional nem o custo do MVP atual.

### 2.2 Plataformas

- Aplicação móvel Android para técnicos, através de Kotlin Multiplatform e Compose Multiplatform;
- Backoffice para administração e Técnico Responsável, preferencialmente web ou desktop em Compose Multiplatform;
- Código partilhado para regras de negócio, modelos, validações, acesso a dados, sincronização e geração dos dados do relatório;
- Preparação arquitetural para futura aplicação iOS, sem a tornar obrigatória no MVP;
- Serviço backend centralizado e base de dados remota.

## 3. Perfis e permissões

### 3.1 Administrador

- Gerir utilizadores, perfis e permissões;
- Configurar dados da empresa, certificações, oficinas, séries documentais e modelos PDF;
- Consultar, criar, editar e arquivar qualquer registo;
- Validar e fechar intervenções;
- Emitir, reemitir e anular documentos, mantendo histórico;
- Exportar dados e consultar auditoria.

### 3.2 Técnico Coordenador de Manutenção

- Gerir clientes, instalações e equipamentos;
- Planear, atribuir e validar intervenções;
- Consultar anomalias, relatórios e histórico;
- Assinar ou validar o relatório como Técnico Coordenador;
- Corrigir intervenções ainda não fechadas;
- Autorizar reabertura de documentos fechados.

O Técnico Coordenador participa e efetua a manutenção em conjunto com o Técnico de Manutenção, ficando ambos identificados e assinando o relatório.

### 3.2.1 Técnico responsável

O técnico responsável da empresa, que assina o termo de responsabilidade do relatório (secção 8.4.1). Decidido em 21/12/2026:

- Tem sempre reconhecimento pela ANEPC. O Técnico Coordenador pode não o ter;
- Tem todas as permissões do Técnico Coordenador;
- Tem de ter o número de contribuinte (NIF) no seu utilizador, escrito por um administrador, porque o termo de responsabilidade o imprime. Para os outros utilizadores é opcional.

### 3.3 Técnico de Manutenção

- Consultar intervenções atribuídas;
- Aceder aos dados do cliente e da manutenção anterior;
- Identificar equipamentos pelo número de cliente e pelo número do extintor (sem códigos QR, decisão 24);
- Executar checklists, registar resultados, materiais, fotografias e observações;
- Assinar a intervenção;
- Recolher assinatura do cliente;
- Gerar uma pré-visualização do relatório.

### 3.4 Administrativo

- Criar e atualizar clientes e instalações;
- Consultar alertas e listagens de manutenções;
- Agendar intervenções e atribuir técnicos;
- Emitir e enviar relatórios validados;
- Não alterar resultados técnicos de intervenções fechadas.

### 3.5 Vários perfis, assinaturas guardadas e conta

Decidido em 21/12/2026:

- Uma pessoa pode ter vários perfis ao mesmo tempo (por exemplo técnico responsável e técnico de manutenção), escolhidos por um administrador. As permissões são as de todos os seus perfis em conjunto;
- Cada utilizador guarda a sua assinatura uma vez na aplicação, e pode substituí-la mais tarde. Mais ninguém a pode definir. É usada em todos os relatórios que assina, pelo que não assina cada manutenção à mão. O cliente continua a assinar no local;
- Ao concluir uma manutenção (secção 7.7), o técnico escolhe o técnico responsável e o Técnico Coordenador entre os utilizadores ativos de cada perfil com assinatura guardada. Havendo apenas um, é escolhido automaticamente; não havendo nenhum, essa linha de assinatura fica em branco e a manutenção pode ser concluída na mesma;
- Cada utilizador tem um ecrã de conta: nome, email e perfis (alterados apenas por um administrador), a assinatura guardada, alteração da palavra-passe, os dados guardados para trabalhar sem ligação (técnicos, Android), aparência (sistema, claro ou escuro), a versão e o ambiente da aplicação, e terminar sessão.

## 4. Estrutura dos dados

### 4.1 Empresa prestadora

Os dados seguintes devem ser configuráveis e nunca ficar gravados diretamente no código:

- Designação legal e designação comercial;
- NIF;
- Logótipo;
- Morada da sede;
- Contactos e email;
- Número de registo ANEPC;
- Identificação e logótipo da certificação NP 4413;
- Entidade certificadora e respetivo logótipo;
- Número/código de certificação;
- Oficinas fixas: designação, morada e identificação;
- Oficinas móveis: matrícula e identificação;
- Modelo, revisão e código interno do impresso;
- Série e regras de numeração do relatório;
- Dados fiscais/documentais necessários à emissão, incluindo ATCUD quando aplicável.

O cabeçalho do modelo fornecido deve ser substituído pela identidade de **Alarmes 24 - Proteção e Incêndios, Lda.**. NIF, registos, certificações, logótipos e restantes dados deverão ser introduzidos no backoffice antes da entrada em produção.

### 4.1.1 Registo e habilitações

A aplicação deve controlar:

- Número de registo da empresa na ANEPC;
- Atividade e âmbito autorizado para manutenção de extintores;
- Data de validade/renovação do registo, quando aplicável;
- Certificado NP 4413, entidade certificadora, número, âmbito e validade;
- Documento digital comprovativo de cada certificado;
- Técnico Responsável reconhecido para extintores e respetiva validade;
- Técnico Coordenador e Técnicos de Manutenção autorizados;
- Formação inicial e contínua, certificados e datas de validade;
- Oficinas fixas e móveis autorizadas;
- Equipamentos de medição sujeitos a calibração, número de série e validade do certificado.

O sistema deve impedir ou sujeitar a autorização administrativa a emissão de relatório oficial quando o registo da entidade, a certificação NP 4413, a habilitação obrigatória ou a calibração necessária estiver caducada.

### 4.2 Cliente

- Identificador interno imutável;
- Número de cliente: o número já atribuído pelo ERP da empresa, introduzido pelos serviços; único;
- Nome ou denominação social;
- NIF/NIPC;
- Morada de faturação;
- Código postal, localidade, concelho e distrito;
- Contacto principal;
- Telefone e email;
- Contactos adicionais;
- Estado: ativo, inativo ou bloqueado. Um cliente fica bloqueado quando, por exemplo, tem uma fatura de um serviço anterior por pagar. A manutenção do cliente mantém-se no agendamento e visível para o técnico, mas a aplicação indica claramente que o cliente está bloqueado: o técnico informa o cliente de que existe um pagamento em atraso e de que a manutenção não pode ser feita até a fatura ser paga;
- Observações administrativas;
- Consentimentos: utilização dos dados pessoais do cliente exclusivamente na aplicação e receção dos relatórios de manutenção por email. O cliente dá-os assinando um formulário de consentimento no local;
- Data de criação e última alteração.

### 4.3 Instalação

Um cliente pode ter várias instalações.

- Identificador interno;
- Cliente associado;
- Nome/designação do local;
- Morada completa;
- Contacto no local;
- Edifício, bloco, piso e zona;
- Coordenadas GPS opcionais;
- Instruções de acesso;
- Periodicidade padrão de manutenção;
- Mês previsto de manutenção;
- Técnico ou equipa habitual;
- Estado da instalação;
- Observações técnicas.

### 4.4 Cadastro do extintor

Cada extintor deve conservar uma identidade permanente e histórico próprio.

- ID interno UUID;
- Número de identificação visível;
- Número de cadastro;
- ~~Código QR único~~ (não usado, decisão 24);
- Número de série;
- Marca/fabricante;
- Tipo de extintor/agente extintor;
- Capacidade em kg ou litros;
- Data de fabrico;
- Data da última prova hidráulica;
- Data do último carregamento;
- Lote do pó químico, nos extintores de pó (o lote do último carregamento; muda quando o extintor é carregado);
- Estado do extintor;
- Pressão do extintor em bar, quando aplicável;
- Tara, carga nominal e peso esperado, quando aplicável;
- Localização detalhada;
- Cliente e instalação associados;
- Edifício, bloco, piso e zona;
- Data de entrada em serviço;
- Fotografia do equipamento e da localização (JPEG, PNG ou WebP, até 10 MB; o Administrador e o Técnico Coordenador adicionam-nas e substituem-nas, e as fotografias substituídas ou eliminadas ficam no histórico);
- Estado cadastral: ativo, temporariamente retirado, substituído, abatido ou transferido;
- Equipamento que substitui ou foi substituído;
- Observações permanentes;
- Datas de criação e alteração e respetivos utilizadores.

Não se deve eliminar fisicamente um extintor com histórico. A desativação deve preservar todas as intervenções anteriores.

## 5. Planeamento e alertas de manutenção

### 5.1 Regra anual

- Cada instalação deve possuir um mês anual de manutenção;
- A próxima manutenção deve ser calculada a partir da data da manutenção validada e da periodicidade configurada;
- Por defeito, a periodicidade é anual;
- O cálculo deve permitir exceções e periodicidades adicionais no futuro;
- Alterar a data futura não pode modificar o histórico.

### 5.2 Alertas

O sistema deve criar alertas automáticos configuráveis, por exemplo:

- 60 dias antes;
- 30 dias antes;
- No primeiro dia do mês previsto;
- Na data limite;
- Após a data limite, como manutenção em atraso.

Os alertas devem aparecer no painel e podem, mediante configuração futura, ser enviados por email ou notificação push.

### 5.3 Listagem mensal

O utilizador deve poder obter a lista de clientes/instalações com manutenção:

- Prevista para determinado mês e ano;
- Em atraso;
- A agendar;
- Agendada;
- Em execução;
- Concluída a aguardar validação;
- Validada e com relatório emitido;
- Cancelada ou adiada.

Filtros mínimos: mês, ano, cliente, localidade, concelho, técnico, estado, tipo de equipamento e prioridade.

Exportações mínimas: PDF, CSV e XLSX.

### 5.4 Agenda

- Criar intervenção a partir do alerta ou da listagem;
- Selecionar cliente, instalação, data, técnico e oficina;
- Apresentar número total de equipamentos previstos;
- Permitir reagendamento com motivo e histórico;
- Impedir duas intervenções simultâneas atribuídas ao mesmo técnico, salvo autorização.

## 6. Recuperação dos dados do ano anterior

Ao selecionar um cliente/instalação para nova manutenção, a aplicação deve:

1. Localizar a última intervenção validada;
2. Criar a nova intervenção com a lista atual de equipamentos ativos;
3. Apresentar, em modo de referência, os dados da última manutenção de cada equipamento;
4. Pré-preencher dados cadastrais que normalmente não mudam;
5. Obrigar o técnico a confirmar ou atualizar os campos técnicos da nova intervenção;
6. Assinalar equipamentos novos, retirados, transferidos ou não encontrados;
7. Manter os valores anteriores imutáveis no histórico;
8. Indicar claramente a origem e data dos dados copiados.

O sistema não deve simplesmente duplicar o relatório antigo. Deve gerar uma nova versão de trabalho ligada à intervenção anterior e exigir confirmação dos resultados atuais.

### 6.1 Resumo quantitativo antes da manutenção

Imediatamente após selecionar o cliente e a instalação, a aplicação deve analisar o cadastro, a última intervenção e os prazos aplicáveis e apresentar um resumo simples com:

- Quantidade total de extintores a considerar na manutenção;
- Quantidade de manutenções anuais a efetuar;
- Quantidade de carregamentos a efetuar;
- Quantidade de provas hidráulicas a efetuar;
- Quantidade estimada de extintores novos a considerar;
- Lista dos extintores incluídos em cada quantidade;
- Motivo que colocou cada extintor na respetiva categoria;
- Possibilidade de confirmar ou corrigir a previsão antes de abrir a intervenção.

Um mesmo extintor pode estar incluído na manutenção e, simultaneamente, necessitar de carregamento ou prova hidráulica. Por isso, os totais devem ser apresentados por operação e não somados como se representassem necessariamente equipamentos distintos.

A indicação de extintores novos corresponde a uma previsão de necessidades identificadas no cadastro ou na preparação do serviço. A decisão final deve ser confirmada durante a intervenção.

### 6.2 Regras normativas configuráveis

As periodicidades, operações, checklists e critérios de rejeição não devem ficar fixos no código. O backoffice deve permitir manter conjuntos de regras com:

- Norma/referencial, incluindo NP 4413;
- Edição ou versão aplicável;
- Data de início e fim de aplicação;
- Tipo, agente e capacidade de extintor abrangidos;
- Operação exigida e periodicidade;
- Critério de seleção para manutenção, carregamento, prova hidráulica ou equipamento novo;
- Campos obrigatórios da checklist;
- Critérios de rejeição associados;
- Estado: rascunho, ativo ou substituído;
- Utilizador que aprovou a ativação.

Cada intervenção deve guardar a versão exata do conjunto de regras utilizado. A atualização das regras nunca pode alterar retroativamente relatórios anteriores.

## 7. Execução da manutenção

### 7.1 Abertura

- Seleção a partir da agenda ou pesquisa do cliente;
- Confirmação da instalação e contactos;
- Seleção de oficina fixa ou móvel;
- Registo de hora, técnico e localização GPS, quando autorizada;
- Sincronização prévia dos dados para trabalho offline.

### 7.2 Identificação dos extintores

- ~~Leitura do QR Code~~ (não usado, decisão 24): o técnico encontra o cliente pelo número e o extintor pelo seu número;
- Pesquisa por número de identificação, cadastro ou série;
- Inclusão de novo extintor no local;
- ~~Deteção de QR duplicado~~ (não usado, decisão 24);
- Aviso se o equipamento pertencer a outra instalação;
- Possibilidade de substituir um extintor mantendo a relação entre ambos.

### 7.3 Valores da checklist

Cada verificação deve aceitar:

- S - Sim / Conforme;
- N - Não / Não conforme;
- N/A - Não aplicável;
- Não verificado, apenas enquanto a intervenção estiver em rascunho.

O fecho deve ser bloqueado quando um campo obrigatório estiver como não verificado.

### 7.4 Verificações do relatório de extintores

O modelo fornecido exige, por extintor:

| Código | Campo | Tipo de valor |
| --- | --- | --- |
| CV | Conformidade da cavilha | S / N / N/A |
| MD | Conformidade da mangueira | S / N / N/A |
| PQ | Conformidade do pó químico | S / N / N/A |
| VM | Conformidade dos manípulos | S / N / N/A |
| TP | Conformidade do tubo de pesca | S / N / N/A |
| SU | Conformidade do suporte do extintor | S / N / N/A |
| IF | Conformidade de funcionamento | S / N / N/A |
| BA | Conformidade da base | S / N / N/A |
| ES | Conformidade da estanquidade do extintor | S / N / N/A |
| SE | Confirmação de segurança do extintor | S / N / N/A |
| TC | Conformidade da tolerância de carga | S / N / N/A |
| CE | Conformidade da marca CE do extintor | S / N / N/A |
| ME | Conformidade do manómetro do extintor | S / N / N/A |

A legenda do modelo não explica o `SE`; a empresa confirmou que é a confirmação de segurança do extintor («Confirmação de segurança do extintor», decisão 4, secção 21), e a legenda do relatório tem de o incluir.

As verificações aplicáveis, e as obrigatórias, dependem do agente extintor e das características do extintor, conforme a NP 4413 aplicável (decisão 11). O relatório oficial de manutenção de extintores da empresa é a base das checklists finais.

### 7.5 Resultado por extintor

- Peso final em kg;
- Peças substituídas;
- Operação efetuada;
- Observação livre;
- Resultado final: APV - Aprovado ou REJ - Rejeitado;
- Fotografias antes/depois, opcionais ou obrigatórias conforme regra;
- Anomalias encontradas;
- Materiais consumidos;
- Necessidade de orçamento ou ação corretiva;
- Identificação do técnico e data/hora.

O resultado REJ deve exigir pelo menos uma não conformidade ou uma observação justificativa.

### 7.5.1 Critérios de rejeição

A aplicação deve possuir um catálogo configurável de critérios de rejeição de extintores, conforme a edição da NP 4413 em vigor e os procedimentos aprovados pela Alarmes 24 - Proteção e Incêndios.

Quando o resultado for `REJ`, deve ser obrigatório selecionar pelo menos um critério. O registo deve incluir:

- Código e designação do critério;
- Versão da NP 4413 ou procedimento em que se baseia;
- Componente/elemento afetado;
- Descrição complementar;
- Evidência fotográfica, quando definida como obrigatória;
- Operação recomendada: reparar, carregar, submeter a prova hidráulica, substituir, abater ou outra configurada;
- Data, Técnico Coordenador e Técnico de Manutenção;
- Indicação de que o extintor ficou ou não operacional no local.

O catálogo deve permitir contemplar, de acordo com a norma e com os procedimentos internos autorizados, situações como deficiências no recipiente, acessórios, agente extintor, pressão, estanquidade, marcações, componentes, funcionamento, prova hidráulica ou impossibilidade técnica/económica de reposição da conformidade. A redação e aplicação final de cada critério devem ser validadas pelo Técnico Responsável/Coordenador com base na cópia licenciada da NP 4413 utilizada pela empresa.

Não deve ser possível classificar como aprovado um extintor que tenha um critério de rejeição impeditivo ativo.

### 7.5.2 Verificação das condições de instalação

Por cada extintor, deve existir uma checklist adicional, distinta das operações internas de manutenção, para registar:

- Existência na localização cadastrada;
- Visibilidade e acessibilidade;
- Ausência de obstruções;
- Sinalização existente e visível;
- Suporte ou nicho em condições;
- Altura de instalação regulamentar;
- Adequação aparente do tipo/agente ao risco identificado;
- Integridade exterior e ausência de dano evidente;
- Localização alterada desde a última manutenção;
- Observação e fotografia, quando exista não conformidade.

O relatório deve distinguir claramente entre `resultado da manutenção do extintor` e `condições da sua instalação`.

### 7.6 Estados de cada equipamento na intervenção

- Previsto;
- Verificado;
- Não encontrado;
- Inacessível;
- Retirado para oficina;
- Substituído;
- Novo;
- Rejeitado;
- Aprovado.

### 7.7 Encerramento no local

- Resumo de equipamentos aprovados, rejeitados, substituídos e não verificados;
- Lista de anomalias;
- Confirmação da operação efetuada;
- Assinatura do Técnico de Manutenção (a assinatura guardada; assina no local se não tiver nenhuma);
- Escolha do técnico responsável e do Técnico Coordenador de Manutenção, cujas assinaturas guardadas são usadas (secção 3.5);
- Assinatura do cliente ou representante, no local;
- Nome legível do representante do cliente;
- Submissão para validação do Técnico Coordenador.

## 8. Relatório Individualizado de Manutenção de Extintores

### 8.1 Formato

- PDF A4 horizontal;
- Cabeçalho com identidade da Alarmes 24 - Proteção e Incêndios;
- Versão ORIGINAL e versão CÓPIA, conforme o modelo fornecido;
- Numeração de páginas;
- Até 12 extintores por página, mantendo linhas de localização e observação;
- Para mais de 12 extintores, gerar páginas adicionais com cabeçalho repetido;
- Conteúdo legível em impressão a preto e branco;
- PDF não editável após validação;
- Nome de ficheiro normalizado, por exemplo: `RIME_<numero>_<cliente>_<data>.pdf`.

### 8.2 Cabeçalho do relatório

- Tipo de exemplar: ORIGINAL ou CÓPIA;
- Título: Relatório Individualizado de Manutenção de Extintores;
- Número do relatório;
- ATCUD, quando aplicável;
- Página atual e total de páginas;
- Cliente;
- Número de cliente;
- Morada da instalação;
- Data da intervenção;
- Logótipo e dados da Alarmes 24 - Proteção e Incêndios;
- Registo ANEPC;
- Certificação NP 4413 e entidade certificadora;
- Outros elementos legais ou de certificação configurados.

### 8.3 Grelha de equipamentos

Por cada extintor, o PDF deve apresentar:

1. Número de identificação;
2. Número de cadastro;
3. Data de fabrico;
4. Número de série;
5. Marca do extintor;
6. Tipo de extintor;
7. Capacidade em kg;
8. Data da última prova hidráulica;
9. Data do último carregamento e lote do pó químico («Lote Pó Químico») nos extintores de pó;
10. Estado do extintor;
11. Pressão do extintor em bar;
12. CV, MD, PQ, VM, TP, SU, IF, BA, ES, SE, TC, CE e ME;
13. Peso final em kg;
14. Peças substituídas;
15. Operação efetuada;
16. Resultado final;
17. Localização;
18. Observação.

### 8.4 Rodapé

- Legenda integral dos códigos;
- Código e revisão do impresso;
- Assinatura do Técnico Coordenador de Manutenção;
- Assinatura do Técnico de Manutenção;
- Assinatura do cliente;
- Seleção de oficina fixa ou móvel;
- Morada da oficina fixa ou matrícula da oficina móvel;
- Elementos legais obrigatórios configuráveis.

### 8.4.1 Termo de responsabilidade

O relatório da empresa (`Relatório Extintores tipo AL24`) começa com um termo de responsabilidade do técnico responsável da empresa (secção 3.2.1), com capacidade técnica reconhecida pela ANEPC no âmbito da Portaria n.º 773/2009. Declara que foi concluída numa data, no edifício identificado, a manutenção dos equipamentos listados («Meios de 1ª Intervenção (Extintores)»), cumprindo as normas técnicas aplicáveis, o Decreto-Lei 220/2008 (republicado pela Lei n.º 123/2019) e a Portaria 1532/2008 (atualizada pela Portaria 135/2020), e que a lista de equipamentos faz parte dele. Mostra:

- O edifício ou recinto, a sua morada, o cliente e o contribuinte do cliente;
- O nome e o contribuinte do técnico responsável (do seu utilizador), e o nome, o NIF, a sede e o registo ANEPC da empresa (configuração, não escritos em cada relatório);
- A data de conclusão, o local e a data da assinatura, e a assinatura guardada do técnico responsável.

### 8.5 Numeração e imutabilidade

- Número único e sequencial por série;
- A numeração só deve ser atribuída no fecho/validação;
- O número não pode ser reutilizado;
- A reemissão deve manter ligação ao documento original;
- Uma correção posterior deve criar nova versão e registar o motivo, utilizador e data;
- Devem ser conservados os dados estruturados usados na geração de cada PDF.

### 8.6 Envio e arquivo

- Download e impressão;
- Envio por email ao cliente;
- Registo de destinatários, data, resultado do envio e reenvios;
- Arquivo por cliente, instalação, ano e intervenção;
- Pesquisa por número de relatório, cliente, NIF, cadastro, série ou data.

## 8-A. Relatório autónomo de registos de segurança e rejeições

Além do Relatório Individualizado de Manutenção de Extintores, a aplicação deve gerar um PDF separado, destinado a apoiar os registos de segurança do cliente.

### 8-A.1 Conteúdo

- Cliente e instalação;
- Data da intervenção;
- Número do relatório individualizado relacionado;
- Técnico Coordenador de Manutenção;
- Técnico de Manutenção;
- Relação dos extintores intervencionados;
- Tipo e motivo de cada operação;
- Manutenções, carregamentos, provas hidráulicas, substituições e extintores novos efetivamente realizados;
- Anomalias verificadas;
- Impacto/efeito da anomalia na operacionalidade;
- Data de deteção;
- Ação corretiva efetuada ou recomendada;
- Estado: resolvida ou pendente;
- Data de resolução, quando aplicável;
- Relação específica dos extintores rejeitados;
- Critério ou critérios de rejeição aplicados a cada extintor;
- Resultado final e indicação de operacionalidade;
- Observações;
- Assinaturas do Técnico Coordenador, Técnico de Manutenção e cliente.

### 8-A.2 Regras

- Deve ser gerado apenas como documento separado, sem sobrecarregar a grelha do relatório individualizado;
- Deve poder ser emitido mesmo quando não existam rejeições, indicando expressamente `Sem extintores rejeitados`;
- Os critérios de rejeição devem ser reproduzidos com o código, designação e versão do referencial aplicável;
- O documento deve ficar associado à mesma intervenção e disponível no histórico do cliente;
- Deve ser exportável isoladamente ou em conjunto com o relatório individualizado;
- Os relatórios e respetivos dados devem ser conservados durante um período mínimo de 10 anos.

## 9. Histórico e rastreabilidade

- Linha temporal por cliente, instalação e equipamento;
- Comparação entre a manutenção atual e a anterior;
- Registo de alterações cadastrais;
- Identificação de quem criou, alterou, validou, reabriu ou anulou;
- Data/hora e dispositivo das ações relevantes;
- Motivo obrigatório para alterações após submissão;
- Proibição de apagar auditoria por utilizadores comuns;
- Acesso rápido a todos os PDFs anteriores.

## 10. Anomalias, propostas e stock

### 10.1 Anomalias

- Tipo, gravidade, descrição e fotografia;
- Equipamento e intervenção associados;
- Ação recomendada;
- Estado: aberta, comunicada, orçamentada, aprovada, resolvida ou rejeitada;
- Prazo recomendado;
- Evidência de resolução.

### 10.2 Proposta/orçamento

- Criar pedido de orçamento a partir das anomalias;
- Agrupar anomalias por cliente e instalação;
- Evitar duplicação de itens já orçamentados;
- Associar posteriormente número/estado do orçamento do sistema comercial.

### 10.3 Stock

- Peças, cargas e equipamentos;
- Stock por oficina fixa, oficina móvel e técnico;
- Consumo automático associado à intervenção;
- Transferências e acertos com auditoria;
- Alertas de stock mínimo;
- Funcionamento preparado para futura integração com ERP.

## 11. Funcionamento offline e sincronização

- O técnico deve conseguir executar a manutenção sem internet;
- Antes da deslocação, devem ser descarregados cliente, instalação, equipamentos, última manutenção, checklists e documentos necessários;
- Fotografias, assinaturas e resultados devem ficar cifrados no dispositivo;
- A sincronização deve retomar automaticamente após falha;
- Cada alteração deve possuir identificador único e versão;
- Conflitos cadastrais devem ser sinalizados para resolução, nunca sobrescritos silenciosamente;
- Um relatório final só pode ser numerado e fechado após sincronização completa com o servidor;
- Deve existir indicador claro de dados pendentes de sincronização.
- O pacote offline atualiza-se sozinho quando o dispositivo tem ligação, no máximo cerca de cada 6 horas, e nunca sobrescreve alterações ainda não enviadas.

## 12. Pesquisa e painéis

### 12.1 Pesquisa global

Pesquisar por:

- Cliente ou NIF;
- Número de cliente;
- Morada ou localidade;
- Número de identificação/cadastro;
- Número de série;
- Número do relatório;
- Técnico;
- Data ou intervalo de datas.

### 12.2 Painel

- Manutenções do mês;
- Manutenções em atraso;
- Intervenções de hoje;
- Intervenções por validar;
- Extintores rejeitados;
- Anomalias abertas;
- Relatórios ainda não enviados;
- Estado de sincronização dos técnicos.

### 12.3 Painel de conformidade da Alarmes 24

O backoffice deve apresentar alertas próprios da empresa para:

- Validade do registo ANEPC;
- Validade do certificado NP 4413;
- Validade do reconhecimento do Técnico Responsável;
- Formação inicial e contínua do Técnico Coordenador e Técnicos de Manutenção;
- Certificados e documentos das oficinas;
- Calibração dos instrumentos de medição;
- Documentação em falta;
- Prazos de renovação próximos;
- Alterações de técnico, âmbito ou outros dados que devam ser comunicadas à ANEPC.

Os prazos de aviso devem ser configuráveis, com valores iniciais de 90, 60 e 30 dias antes da validade.

## 13. Regras de validação essenciais

- Datas não podem ser posteriores à data da intervenção, salvo próxima manutenção;
- Data da última prova hidráulica e último carregamento devem ser coerentes com o histórico;
- Capacidade, pressão e peso devem respeitar unidade e limites configurados por tipo;
- Cadastro e número de série devem ter regras de unicidade configuráveis;
- Equipamento rejeitado exige motivo;
- Peça substituída deve permitir associar artigo e quantidade;
- Assinaturas devem guardar autor, data/hora e vínculo à versão do documento;
- Não permitir fechar intervenção sem técnico, cliente, instalação, data, oficina e resultados obrigatórios;
- O Técnico Coordenador deve validar a intervenção antes da emissão definitiva, salvo fluxo especial devidamente autorizado;
- Mudanças de cliente ou instalação de um equipamento devem gerar evento de transferência.

## 14. Modelo de dados mínimo

Entidades principais:

- `CompanyProfile`;
- `Certification`;
- `Workshop`;
- `User`, `Role`, `Permission`;
- `Customer`, `CustomerContact`;
- `Site`, `Building`, `Floor`, `Zone`;
- `Equipment`, `ExtinguisherDetails`, `EquipmentLocation`;
- `MaintenancePlan`, `Alert`, `WorkOrder`;
- `MaintenanceVisit`, `EquipmentInspection`;
- `ChecklistTemplate`, `ChecklistItem`, `ChecklistAnswer`;
- `ComplianceRuleSet`, `RejectionCriterion`, `Qualification`, `CalibrationCertificate`;
- `Anomaly`, `Photo`, `Signature`;
- `Part`, `StockLocation`, `StockMovement`;
- `Report`, `ReportVersion`, `DocumentNumberSequence`;
- `AuditEvent`, `SyncOperation`.

Todas as entidades sincronizáveis devem incluir pelo menos `id`, `createdAt`, `createdBy`, `updatedAt`, `updatedBy`, `version` e estado de eliminação lógica quando aplicável.

## 15. Arquitetura Kotlin Multiplatform

### 15.1 Organização sugerida

- `shared/domain`: entidades, value objects e regras de negócio;
- `shared/data`: repositórios, base de dados local, API e sincronização;
- `shared/presentation`: view models e estados partilhados;
- `shared/reporting`: modelos e transformação de dados para relatórios;
- `composeApp`: interfaces Android e desktop/web;
- `androidApp`: integrações específicas Android;
- `backend`: API, autenticação, tarefas agendadas, geração/arquivo de PDF e notificações.

### 15.2 Tecnologias recomendadas

- Kotlin Multiplatform;
- Compose Multiplatform;
- Coroutines e Flow;
- Ktor Client para API;
- Kotlinx Serialization;
- SQLDelight ou Room KMP para base local;
- Injeção de dependências compatível com KMP;
- Backend Kotlin com Ktor ou Spring Boot;
- PostgreSQL no servidor;
- Armazenamento de objetos para PDFs, fotografias e assinaturas;
- API REST versionada, podendo futuramente suportar eventos/webhooks.

### 15.3 Geração de PDF

Recomenda-se gerar o PDF definitivo no servidor para garantir:

- Layout idêntico em todas as plataformas;
- Numeração transacional;
- Uso controlado dos logótipos e certificações;
- Integridade, arquivo e versionamento;
- Menor risco de diferenças de fontes ou paginação nos dispositivos.

A aplicação móvel pode gerar uma pré-visualização, mas o documento oficial deve resultar dos dados sincronizados e validados no servidor.

## 16. API mínima

- Autenticação e renovação de sessão;
- Utilizadores e permissões;
- Clientes, contactos e instalações;
- Equipamentos;
- Planos, alertas e ordens de trabalho;
- Download do pacote offline;
- Submissão/sincronização de intervenções;
- Upload de fotografias e assinaturas;
- Validação e fecho;
- Geração, consulta, download e envio de relatórios;
- Anomalias, stock e movimentos;
- Auditoria e exportações.

Todas as operações de escrita devem aceitar chaves de idempotência para evitar duplicações durante a sincronização.

## 17. Segurança e proteção de dados

- Autenticação segura e controlo por perfil;
- Sessões com expiração e revogação;
- Cifragem em trânsito e em repouso;
- Base local e ficheiros offline cifrados;
- Bloqueio por PIN/biometria no dispositivo;
- Registo de acessos e ações críticas;
- Cópias de segurança automáticas e testes de reposição;
- Política de retenção com mínimo de 10 anos para relatórios e registos de segurança;
- Minimização de dados pessoais e cumprimento do RGPD;
- Possibilidade de exportar os dados de um cliente;
- Remoção segura de dados locais após conclusão/sincronização, segundo política;
- Segredos, chaves e credenciais fora do código e dos repositórios.

## 18. Requisitos não funcionais

- Interface em português de Portugal;
- Datas no formato `dd/MM/yyyy`;
- Fuso horário configurável, por defeito Europe/Lisbon;
- Operações comuns com resposta inferior a 2 segundos em condições normais;
- Pesquisa paginada e capaz de gerir dezenas de milhares de equipamentos;
- Disponibilidade do serviço central adequada à operação da empresa;
- Acessibilidade: contraste, tamanho mínimo de toque e suporte a aumento de texto;
- Compatibilidade inicial com tablets e telemóveis Android de uso corrente;
- Logs técnicos sem exposição de dados sensíveis;
- Monitorização de erros e tarefas agendadas;
- Testes automatizados das regras, sincronização, numeração e geração de PDF.

## 19. Critérios de aceitação do MVP

O MVP será aceite quando for possível:

1. Criar um cliente com uma ou mais instalações;
2. Cadastrar extintores;
3. Definir o mês anual de manutenção;
4. Visualizar alertas e listagem mensal;
5. Criar e atribuir uma intervenção;
6. Abrir a intervenção no Android, incluindo offline;
7. Recuperar a última manutenção e confirmar os dados atuais;
8. Apresentar previamente as quantidades de manutenções, carregamentos, provas hidráulicas e extintores novos;
9. Preencher todos os campos e verificações do modelo fornecido;
10. Aplicar critérios configuráveis de rejeição;
11. Registar anomalias, fotografias, peças e operações;
12. Recolher as três assinaturas previstas;
13. Sincronizar sem duplicar dados;
14. Validar a intervenção e atribuir número único;
15. Gerar PDF A4 horizontal com ORIGINAL e CÓPIA e paginação correta;
16. Gerar o relatório autónomo de registos de segurança e rejeições;
17. Arquivar, pesquisar, descarregar e enviar os PDFs;
18. Consultar histórico completo por cliente e extintor;
19. Criar automaticamente a próxima manutenção anual;
20. Alertar para validades de registos, certificados, formação e calibrações;
21. Registar todas as ações críticas em auditoria.

## 20. Fases sugeridas

### Fase 1 - MVP de extintores

- Utilizadores e permissões;
- Clientes, instalações e cadastro de extintores;
- ~~QR Code~~ (abandonado, decisão 24);
- Agenda, alertas e listagem mensal;
- Aplicação Android offline;
- Checklist e histórico anual;
- Assinaturas;
- Validação e PDF segundo o modelo;
- Auditoria e arquivo;
- Publicação dos ambientes stg e prod no Railway (backend, base de dados, armazenamento de ficheiros e aplicação web), com pipelines automáticos.

### Fase 2 - Operação integrada

- Stock e oficinas;
- Anomalias e pedidos de orçamento;
- Envio automático de documentos;
- Dashboards e exportações avançadas;
- Integração com ERP.

### Evoluções futuras não incluídas

- Outros equipamentos e sistemas SCIE, apenas após validação da aplicação de extintores;
- Portal do cliente;
- Aplicação iOS, caso necessária;
- Indicadores de desempenho e manutenção preditiva.

## 21. Decisões pendentes antes do desenvolvimento

1. Dados legais definitivos da Alarmes 24 - Proteção e Incêndios. Decidido: Alarmes 24 - Proteção e Incêndios, Lda., NIF 519 150 112; sede na Quinta Dr. Beirão, Lote 14, Loja 2 R/C, 6000-140 Castelo Branco, telefone 272 240 960; filial na Rua Prof. Henrique Barros 26A, Loja 10, 2685-338 Prior Velho, telefone 217 279 561. O modelo do relatório da empresa indica o NIF 519159112, que falha o dígito de controlo; é usado o 519 150 112, das imagens do cabeçalho (a confirmar);
2. Número de registo ANEPC e dados exatos da certificação NP 4413. Decidido: registo ANEPC 3452651 (Portaria n.º 773/2009); os relatórios seguem a NP 4413:2019;
3. Logótipos autorizados e regras gráficas do novo cabeçalho. Decidido: o logótipo em escudo da empresa («Alarmes 24 - Proteção e Incêndios») e os seus cabeçalhos com o nome da empresa, NIF, registo ANEPC, sede, filial e telefones;
4. Significado e designação final da coluna `SE`. Decidido: confirmação de segurança do extintor («SE - Confirmação de segurança do extintor»), uma verificação como as restantes (secção 7.4);
5. Regras oficiais de numeração do relatório e aplicação do ATCUD;
6. Oficinas. Decidido: uma oficina fixa, Quinta Dr. Beirão, Lote 14, Loja R/C, 6000-140 Castelo Branco, e uma oficina móvel, a viatura com matrícula 70-LA-05. O técnico seleciona a oficina ao abrir a intervenção de manutenção (secção 7.1). As oficinas são configuração, para se poderem acrescentar outras;
7. Se ORIGINAL e CÓPIA devem integrar um único PDF ou ficheiros separados;
8. Plataformas obrigatórias do backoffice: web, desktop ou ambas;
9. Fornecedor de email e notificações. Decidido (2026-12-21): Resend. A chave da API é definida no Railway, nunca no repositório; o domínio de envio tem de ser verificado no Resend com registos DNS;
10. ERP a integrar e campos de correspondência. Decidido: não há importação inicial; clientes e instalações são introduzidos manualmente no arranque. Uma integração futura com o ERP da empresa (número de cliente, nome, NIF, morada e outros dados) tem de ser possível, e a arquitetura deve facilitá-la (o ERP e os campos ainda estão por definir);
11. Regras finais das checklists por tipo/capacidade de extintor. Decidido em princípio: o relatório oficial de manutenção de extintores da empresa é a base dos campos de verificação obrigatórios para cada tipo e capacidade de extintor; as checklists adaptam-se ao agente extintor e às características do equipamento, conforme a NP 4413 aplicável. A aguardar o relatório, que a empresa vai enviar;
12. Critérios de rejeição. Decidido: os previstos na NP 4413, na edição em vigor; a aplicação permite selecionar os motivos de rejeição aplicáveis ao equipamento. A aguardar a lista de critérios da edição que a empresa aplica;
13. Regras exatas que determinam carregamento, prova hidráulica e previsão de extintor novo. Decidido: a periodicidade e as condições seguem a NP 4413, conforme o tipo de extintor, o agente extintor e as características do equipamento; não se aplicam automaticamente 5 e 10 anos a todos os equipamentos. A aguardar as regras da norma pela empresa. Até lá, a aplicação ainda mostra os valores provisórios (prova hidráulica a cada 10 anos desde a última ou o fabrico, carregamento a cada 5 anos desde o último, a entrada em serviço ou o fabrico, aviso 90 dias antes), que têm de ser substituídos por regras por agente e tipo;
14. Prazos e documentos a controlar no painel de conformidade;
15. Eventos que geram notificações push;
16. Canal de recuperação da palavra-passe (email ou SMS), dependendo do ponto 9;
17. Eventos e indicadores de analytics a medir na aplicação (Firebase Analytics);
18. Se os utilizadores podem criar a sua própria conta no ecrã de início de sessão (o design mostra um botão "Criar conta"). Decidido: apenas os administradores criam contas (secção 3.1); o ecrã de início de sessão não tem o botão "Criar conta";
19. Número de cliente. Decidido: é gerado pelo ERP da empresa e introduzido manualmente na aplicação;
20. O que significa um cliente "bloqueado". Decidido: por exemplo, uma fatura por pagar; a manutenção mantém-se agendada e visível, a aplicação assinala o cliente, e a manutenção não é feita até a fatura ser paga;
21. Consentimentos e preferências de envio. Decidido: consentimento para utilizar os dados pessoais apenas na aplicação e para receber relatórios por email, assinado pelo cliente no local, separadamente do relatório; e um email de lembrete um mês antes da manutenção agendada;
22. Se devem ser aceites números de contribuinte estrangeiros. Decidido: para já, apenas NIF português, validado pelo dígito de controlo; números estrangeiros poderão ser acrescentados mais tarde;
23. Regras do cadastro de extintores (secção 4.4). Valores em uso, a confirmar: apenas o Administrador e o Técnico Coordenador registam e alteram extintores, os restantes perfis consultam; o número de identificação visível é único entre os extintores em serviço de uma instalação e o número de série é único em todos; os tipos são uma lista fixa (pó ABC, pó BC, CO₂, água, água com aditivo, espuma, outro com descrição); um extintor pode ser transferido para qualquer instalação ativa. Decidido: os técnicos podem registar no local, durante uma intervenção de manutenção, um extintor que não esteja no cadastro do cliente, com a identificação e as características; passa a integrar o cadastro do cliente e fica associado à intervenção em curso;
24. Códigos QR. Decidido para já: a aplicação não usa códigos QR. Os equipamentos são identificados pelo número de cliente e pelo número visível do extintor (secções 4.4 e 7.2). Os códigos QR poderão ser adotados mais tarde, por isso os pontos sobre QR são mantidos, assinalados como não usados, em vez de removidos;
25. Regras do planeamento de manutenções (secções 5.1 a 5.3). Valores em uso, a confirmar: enquanto as visitas de manutenção não forem registadas na aplicação, o escritório indica a data da última manutenção de cada instalação; a próxima manutenção é o primeiro mês do plano (o mês previsto e depois a cada periodicidade) pelo menos meio período depois da última, ou o mês da última mais a periodicidade se não houver mês previsto, ou o primeiro mês do plano a partir de agora se não houver última manutenção; sem nenhum dos dois fica «por agendar»; fica em atraso quando o seu mês passa; alertas 60 e 30 dias antes do primeiro dia desse mês (configuráveis), durante o mês, no último dia e quando em atraso.
26. Manutenções (secções 6 e 7). Valores em uso, a confirmar: todos os tipos de extintor têm as 13 verificações, com N/A quando não se aplicam; uma lista inicial de motivos de rejeição, todos a impedir APV, até chegarem os critérios da NP 4413:2019 (decisão 12); as assinaturas do Técnico de Manutenção e do cliente (com o nome legível) são obrigatórias; o técnico responsável e o Técnico Coordenador são escolhidos ao concluir e são usadas as assinaturas guardadas, ficando em branco a linha sem ninguém para escolher (decidido em 21/12/2026, secção 3.5); o cadastro segue a manutenção quando esta é validada (decisão 27).
27. Validação das manutenções (secções 3.2, 5.1, 9 e 13). Decidido: um Técnico Coordenador, um técnico responsável ou um Administrador valida cada manutenção submetida. Quando encontra um erro, corrige ele próprio o registo antes de validar, com um motivo obrigatório que fica guardado com quem corrigiu, quando, e o registo como estava; as assinaturas recolhidas no local mantêm-se. Devolver a manutenção ao técnico pode ser acrescentado mais tarde, se for preciso. Valores em uso, a confirmar: validar atualiza o cadastro (última manutenção, datas de carregamento e prova hidráulica, extintores retirados para oficina ficam fora de serviço); uma manutenção validada já não pode ser corrigida; um coordenador pode validar uma manutenção feita por si; o número do relatório e o PDF chegam com o relatório (decisão 5).

## 22. Documento de referência

Este requisito foi elaborado com base no ficheiro `RelatorioIndividualizadoManutencao_PN02.pdf`, composto por duas páginas: primeira folha ORIGINAL e segunda folha CÓPIA. O PDF existente serve como referência de campos e estrutura; o cabeçalho e a identidade serão substituídos pelos da Alarmes 24 - Proteção e Incêndios.
