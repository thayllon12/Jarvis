# GraveWave

GraveWave é um equalizador Android nativo com interface escura, controles de bandas e perfis rápidos de áudio.

## Recursos

- Interface nativa Android com tema escuro.
- Controles de equalização por banda.
- Perfis Flat, Bass, Vocal e Treble.
- Controle para ativar e desativar o efeito.
- Tentativa de conexão ao efeito de equalização do mix de saída do Android.

## Compilar

Requer JDK 17, Android SDK 35 e Gradle 8.9.

```bash
gradle assembleDebug
```

O APK de depuração é gerado em `app/build/outputs/apk/debug/app-debug.apk`.

## GitHub Actions

O workflow **Build GraveWave APK** compila o app automaticamente em cada push para `main`. O APK fica disponível nos artefatos da execução.

## Compatibilidade de áudio

O acesso ao equalizador global depende do suporte do Android e do fabricante. Alguns dispositivos bloqueiam efeitos anexados ao mix global; nesses aparelhos, o app informa que o efeito não está disponível.
