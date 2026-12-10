# Histórias para sonhar — Android

Leitor nativo para Android 6.0 (API 23) ou superior, em português, sem login, anúncios ou conexão de rede.

- Biblioteca organizada por coleção, com busca por título e descrição.
- Conteúdo Markdown convertido durante a compilação para HTML local, com capítulos, parágrafos, diálogos e ênfase, sem marcadores Markdown nem links de navegação do GitHub.
- Modo noturno por padrão, modo claro, ajuste do tamanho de letra e navegação entre histórias.
- Progresso aproximado por história e retomada da última leitura, armazenados no dispositivo.
- A fonte dos textos continua sendo o Markdown na raiz do repositório. Uma nova compilação incorpora alterações e novos contos automaticamente.

## Instalação para teste

Abra a aba [Actions](https://github.com/EduardoKrausME/historias-sonhar/actions/workflows/android.yml), selecione uma execução concluída com sucesso e baixe o artefato `historias-para-sonhar-android`. Extraia o arquivo ZIP e instale `app-debug.apk` no Android. Pode ser necessário autorizar a instalação de aplicativos de fontes externas para o navegador ou gerenciador de arquivos. O APK é de teste, assinado com chave de depuração, não uma publicação na Play Store.

## Compilação local

Requisitos: JDK 17, Gradle 8.9, Android SDK com plataforma 35 e Python 3. Em Android Studio, abra esta pasta `android`, configure o SDK e selecione Gradle 8.9.

```sh
python3 android/scripts/test_library.py
cd android
gradle :app:assembleDebug
```

O APK é gerado em `app/build/outputs/apk/debug/app-debug.apk`. O teste do conversor verifica o catálogo, o escape de HTML e a renderização de títulos, parágrafos e ênfase. O leitor não executa JavaScript nem acessa URLs externas. Não há permissão de internet no manifesto.
