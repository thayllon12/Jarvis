# Dev3D AI

Editor 3D mobile-first para assets de jogos Roblox, com núcleo em Rust.

## Stack
- Bevy 0.17.3: viewport 3D, câmera, objetos e interface.
- Axum: backend HTTP em Rust.
- Serde: serialização e validação de projetos JSON.

## Implementado nesta base
- Viewport 3D com iluminação e grade.
- Câmera orbital, zoom e pan por mouse.
- Cubo, esfera, cilindro, plano e cone.
- Seleção aproximada por ray/sphere picking.
- Transformação por teclado, duplicação e exclusão.
- Salvar/abrir cena JSON com validação básica.
- Backend com health e status do provedor.

Pendente: edição de vértices/faces e extrusão, gizmos touch, undo/redo, inspector/materials, importação/exportação GLB/OBJ/FBX validada, adaptador real de geração IA e APK testado. Sem adaptador configurado, geração retorna HTTP 501; nada é simulado.

## Executar
```bash
cargo run --bin dev3d-editor
cargo run --bin dev3d-server
cargo fmt --all -- --check
cargo check --all-targets
cargo test
```

Requisitos: Rust stable (1.88+ recomendado). Para Android: SDK/NDK, JDK, target Rust Android, linker e fluxo de empacotamento Bevy configurados. Veja docs/ANDROID.md. Este commit não contém APK testado.

Segurança: chaves apenas no backend; IA deverá emitir operações estruturadas allowlisted, nunca código executável.


## Android APK

The Android build is automated with GitHub Actions. Open the **Dev3D Android APK** workflow and download the `Dev3D-AI-Android-APK` artifact after a successful run. The first Android build uses Bevy's NativeActivity backend for a self-contained APK package.


The Android APK workflow now installs the required SDK packages directly in its setup step.

Android build workflow uses the current SDK setup action and installs the pinned NDK/toolchain packages.
