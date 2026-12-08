# Dev Screen Recorder

Aplicativo Android nativo para gravar a tela em MP4 usando a API MediaProjection.

## Recursos iniciais
- Interface Android nativa em Jetpack Compose, com tema escuro.
- Iniciar/parar gravação com consentimento do Android.
- Serviço em primeiro plano para manter a captura ativa.
- Gravação MP4 com áudio do microfone opcional.
- Arquivos salvos em Movies/DevScreenRecorder.
- Build de APK de debug pelo GitHub Actions.

## Compilar
Abra o projeto no Android Studio ou execute `./gradlew assembleDebug`.
O APK é gerado em `app/build/outputs/apk/debug/app-debug.apk`.

## Requisitos
Android 10 (API 29) ou superior; a captura depende da autorização MediaProjection exibida pelo próprio Android.
