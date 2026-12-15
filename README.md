# IPTV Player (Android)

Player IPTV para servidores compatíveis com Xtream Codes (`player_api.php`), incluindo o seu painel.

## Aviso importante

**Este código NÃO foi compilado nem testado.** Foi escrito em um ambiente sem acesso ao Android SDK e sem acesso ao seu servidor. Pode haver erros de compilação pequenos na primeira tentativa de build; se aparecerem, envie a mensagem de erro para corrigirmos.

## Recursos

- Login com URL, usuário e senha (a URL é normalizada: aceita `host:porta`, remove `/player_api.php` etc.)
- Canais ao vivo, filmes e séries (categorias, busca, capas, temporadas e episódios)
- Favoritos de canais e filmes (por usuário)
- Últimos 20 conteúdos assistidos (por usuário)
- Ajustes: detalhes da conta (status, vencimento, dias restantes, conexões, teste grátis), alterar URL/usuário/senha (a nova conexão é testada antes de salvar), formato dos canais (TS ou HLS), limpar histórico, sair
- Player Media3/ExoPlayer, tenta formatos alternativos automaticamente
- Funciona em celular, tablet e Android TV

## Como gerar o APK

### Opção 1 – GitHub Actions (sem instalar nada)
1. Crie um repositório (pode ser privado) e envie todos os arquivos desta pasta.
2. Abra a aba **Actions** > **Build APK** > **Run workflow**.
3. Ao terminar, baixe o artefato **IPTVPlayer-debug** (contém o `.apk`).

### Opção 2 – Android Studio
1. Abra esta pasta no Android Studio (Koala ou mais novo).
2. Aguarde a sincronização do Gradle.
3. **Build > Build APK(s)**. O arquivo fica em `app/build/outputs/apk/debug/`.

### Linha de comando
```
./gradlew :app:assembleDebug
```
(exige JDK 17 e Android SDK 34).

## Instalação
Copie o `.apk` para o aparelho e permita "instalar apps de fontes desconhecidas".

## Observações

- **HTTP (sem SSL):** o app permite conexões `http://` porque a maioria dos servidores IPTV não usa HTTPS.
- **Senha salva em texto simples** no armazenamento privado do app (sem criptografia).
- **Áudio AC3/EAC3:** alguns aparelhos não decodificam esses codecs; o vídeo pode abrir sem som.
- **Assinatura:** o release usa a chave de debug, a menos que você defina `KEYSTORE_PATH`, `KEYSTORE_PASSWORD`, `KEY_ALIAS` e `KEY_PASSWORD`. No GitHub, use os secrets `KEYSTORE_BASE64` (arquivo .jks em base64), `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`.
- **Marca própria:** troque o nome em `res/values/strings.xml`, o `applicationId` em `app/build.gradle.kts` e os ícones em `res/mipmap-*`.
- Use apenas com conteúdo que você tem autorização para distribuir.
