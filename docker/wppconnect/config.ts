// Config do WPPConnect Server usada apenas no docker-compose deste projeto.
// Baseado no config.ts padrão do wppconnect-server (mesmas chaves, mesmos
// tipos) — secretKey e port lidos de variável de ambiente para seguir a
// mesma convenção de configuração via env do resto do docker-compose.yml.
// Copiado para src/config.ts e compilado junto no build (ver Dockerfile
// deste diretório) — só assim os valores realmente entram no dist/ que o
// servidor executa; montar isto como volume em runtime não tem efeito.
import { ServerOptions } from './types/ServerOptions';

export default {
  secretKey: process.env.SECRET_KEY || 'THISISMYSECURETOKEN',
  host: 'http://localhost',
  port: process.env.PORT || '21465',
  deviceName: 'CRM Imobiliario',
  poweredBy: 'WPPConnect-Server',
  startAllSession: true,
  tokenStoreType: 'file',
  maxListeners: 15,
  customUserDataDir: './userDataDir/',
  webhook: {
    // url fica null de propósito: cada instância/tenant registra sua própria
    // URL de webhook (com o webhookToken dela) no momento do start-session,
    // não faz sentido um único webhook global aqui.
    url: null,
    autoDownload: true,
    uploadS3: false,
    readMessage: true,
    allUnreadOnStart: false,
    listenAcks: true,
    onPresenceChanged: false,
    onParticipantsChanged: false,
    onReactionMessage: false,
    onPollResponse: false,
    onRevokedMessage: false,
    onLabelUpdated: false,
    onSelfMessage: false,
    ignore: ['status@broadcast'],
  },
  websocket: {
    autoDownload: false,
    uploadS3: false,
  },
  chatwoot: {
    sendQrCode: true,
    sendStatus: true,
  },
  archive: {
    enable: false,
    waitTime: 10,
    daysToArchive: 45,
  },
  log: {
    level: 'info',
    logger: ['console'],
  },
  createOptions: {
    browserArgs: [
      '--disable-web-security',
      '--no-sandbox',
      '--disable-gpu',
      '--disable-dev-shm-usage',
      '--disable-extensions',
      '--mute-audio',
    ],
    linkPreviewApiServers: null,
    // Padrão da lib é 60000ms — insuficiente no primeiro pareamento (tempo de
    // pegar o celular e escanear). "Auto Close Called" fecha a sessão antes.
    autoClose: 180000,
  },
  mapper: {
    enable: false,
    prefix: 'tagone-',
  },
  db: {
    mongodbDatabase: 'tokens',
    mongodbCollection: '',
    mongodbUser: '',
    mongodbPassword: '',
    mongodbHost: '',
    mongoIsRemote: true,
    mongoURLRemote: '',
    mongodbPort: 27017,
    redisHost: 'localhost',
    redisPort: 6379,
    redisPassword: '',
    redisDb: 0,
    redisPrefix: 'docker',
  },
  aws_s3: {
    region: 'sa-east-1' as any,
    access_key_id: null,
    secret_key: null,
    defaultBucketName: null,
    endpoint: null,
    forcePathStyle: null,
  },
} as unknown as ServerOptions;
