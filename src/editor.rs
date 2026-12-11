use bevy::input::mouse::{MouseMotion, MouseWheel};
use bevy::prelude::*;
use serde::{Deserialize, Serialize};
use std::{collections::VecDeque, fs, path::PathBuf};
use uuid::Uuid;

#[derive(Debug, Clone, Copy, Serialize, Deserialize)]
#[serde(rename_all = "snake_case")]
enum Primitive { Cube, Sphere, Cylinder, Plane, Cone }

#[derive(Debug, Clone, Serialize, Deserialize)]
struct ObjectDoc {
    id: Uuid, name: String, primitive: Primitive,
    position: [f32; 3], rotation: [f32; 3], scale: [f32; 3],
    color: [f32; 4], visible: bool,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
struct ProjectDoc { format: String, version: u32, objects: Vec<ObjectDoc> }

impl ProjectDoc {
    fn validate(&self) -> Result<(), String> {
        if self.format != "dev3d-scene" || self.version != 1 {
            return Err("Formato/versão de projeto não suportado".into());
        }
        if self.objects.len() > 20_000 { return Err("Limite de 20.000 objetos excedido".into()); }
        for o in &self.objects {
            if o.name.trim().is_empty() || o.name.len() > 128 { return Err("Nome inválido".into()); }
            for n in o.position.iter().chain(o.rotation.iter()).chain(o.scale.iter()).chain(o.color.iter()) {
                if !n.is_finite() { return Err("Valor não finito no projeto".into()); }
            }
            if o.scale.iter().any(|v| v.abs() < 0.0001 || v.abs() > 10_000.0) {
                return Err("Escala fora do limite".into());
            }
        }
        Ok(())
    }
}

#[derive(Component)]
struct SceneObject { id: Uuid, name: String, primitive: Primitive }

#[derive(Component)]
struct EditorCamera;

#[derive(Resource)]
struct OrbitCamera { focus: Vec3, yaw: f32, pitch: f32, distance: f32 }

impl Default for OrbitCamera {
    fn default() -> Self { Self { focus: Vec3::ZERO, yaw: 0.72, pitch: -0.42, distance: 9.0 } }
}

#[derive(Clone, Copy)]
enum Action {
    Add(Primitive), Duplicate, Delete, MoveX(f32), MoveY(f32), MoveZ(f32),
    Scale(f32), Save, Open, Focus,
}

#[derive(Resource)]
pub struct EditorState {
    selected: Option<Uuid>,
    counter: usize,
    actions: VecDeque<Action>,
    path: PathBuf,
    status: String,
}

impl Default for EditorState {
    fn default() -> Self {
        Self {
            selected: None, counter: 1, actions: VecDeque::new(),
            path: std::env::var_os("DEV3D_PROJECT_PATH").map(PathBuf::from)
                .unwrap_or_else(|| PathBuf::from("dev3d-project.json")),
            status: "READY · DEV3D AI".into(),
        }
    }
}

pub struct EditorPlugin;

impl Plugin for EditorPlugin {
    fn build(&self, app: &mut App) {
        app.insert_resource(OrbitCamera::default())
            .add_systems(Startup, (setup_world, setup_camera, setup_ui).chain())
            .add_systems(Update, (
                camera_control, button_control, keyboard_control, select_object, execute_actions, update_status,
            ).chain());
    }
}

fn setup_world(
    mut commands: Commands,
    mut meshes: ResMut<Assets<Mesh>>,
    mut materials: ResMut<Assets<StandardMaterial>>,
    mut state: ResMut<EditorState>,
) {
    commands.spawn((
        DirectionalLight { illuminance: 12_000.0, shadows_enabled: true, ..default() },
        Transform::from_rotation(Quat::from_euler(EulerRot::XYZ, -0.9, -0.55, 0.0)),
    ));
    commands.insert_resource(AmbientLight {
        color: Color::srgb(0.72, 0.79, 0.95), brightness: 260.0, ..default()
    });
    for i in -20..=20 {
        let tint = if i == 0 { Color::srgb(0.28, 0.36, 0.48) } else { Color::srgb(0.105, 0.13, 0.18) };
        let mat = materials.add(StandardMaterial { base_color: tint, unlit: true, ..default() });
        commands.spawn((Mesh3d(meshes.add(Cuboid::new(40.0, 0.008, 0.008))),
            MeshMaterial3d(mat.clone()), Transform::from_xyz(0.0, 0.0, i as f32)));
        commands.spawn((Mesh3d(meshes.add(Cuboid::new(0.008, 0.008, 40.0))),
            MeshMaterial3d(mat), Transform::from_xyz(i as f32, 0.0, 0.0)));
    }
    let doc = new_doc(Primitive::Cube, 1);
    spawn_object(&mut commands, &mut meshes, &mut materials, &doc);
    state.selected = Some(doc.id);
}

fn setup_camera(mut commands: Commands) {
    commands.spawn((
        Camera3d::default(),
        Transform::from_xyz(6.0, 4.0, 7.0).looking_at(Vec3::ZERO, Vec3::Y),
        EditorCamera,
    ));
}

fn new_doc(kind: Primitive, index: usize) -> ObjectDoc {
    ObjectDoc {
        id: Uuid::new_v4(),
        name: format!("{:?}_{index:02}", kind),
        primitive: kind,
        position: [0.0, 0.75, 0.0],
        rotation: [0.0; 3], scale: [1.0; 3],
        color: [0.36, 0.55, 0.86, 1.0], visible: true,
    }
}

fn spawn_object(
    commands: &mut Commands,
    meshes: &mut Assets<Mesh>,
    materials: &mut Assets<StandardMaterial>,
    doc: &ObjectDoc,
) {
    let mesh = match doc.primitive {
        Primitive::Cube => meshes.add(Cuboid::new(1.4, 1.4, 1.4)),
        Primitive::Sphere => meshes.add(Sphere::new(0.75).mesh().uv(32, 20)),
        Primitive::Cylinder => meshes.add(Cylinder::new(0.65, 1.5)),
        Primitive::Plane => meshes.add(Plane3d::default().mesh().size(2.0, 2.0)),
        Primitive::Cone => meshes.add(Cone::new(0.75, 1.6)),
    };
    let mat = materials.add(StandardMaterial {
        base_color: Color::srgba(doc.color[0], doc.color[1], doc.color[2], doc.color[3]),
        metallic: 0.12, perceptual_roughness: 0.48, ..default()
    });
    let (rx, ry, rz) = (doc.rotation[0].to_radians(), doc.rotation[1].to_radians(), doc.rotation[2].to_radians());
    commands.spawn((
        Mesh3d(mesh), MeshMaterial3d(mat),
        Transform { translation: Vec3::from_array(doc.position),
            rotation: Quat::from_euler(EulerRot::XYZ, rx, ry, rz),
            scale: Vec3::from_array(doc.scale) },
        SceneObject { id: doc.id, name: doc.name.clone(), primitive: doc.primitive },
        Visibility::Visible,
    ));
}

fn camera_control(
    buttons: Res<ButtonInput<MouseButton>>, keys: Res<ButtonInput<KeyCode>>,
    mut motion: MessageReader<MouseMotion>, mut wheel: MessageReader<MouseWheel>,
    mut orbit: ResMut<OrbitCamera>, mut camera: Query<&mut Transform, With<EditorCamera>>,
) {
    let rotating = buttons.pressed(MouseButton::Middle) || buttons.pressed(MouseButton::Right);
    let panning = keys.pressed(KeyCode::ShiftLeft) && buttons.pressed(MouseButton::Middle);
    for ev in motion.read() {
        if rotating && !panning {
            orbit.yaw -= ev.delta.x * 0.008;
            orbit.pitch = (orbit.pitch - ev.delta.y * 0.008).clamp(-1.48, 1.42);
        } else if panning {
            let right = Vec3::new(orbit.yaw.cos(), 0.0, -orbit.yaw.sin());
            let pan_speed = orbit.distance * 0.0015;
            let pan_delta = (-right * ev.delta.x + Vec3::Y * ev.delta.y) * pan_speed;
            orbit.focus += pan_delta;
        }
    }
    for ev in wheel.read() {
        orbit.distance = (orbit.distance * (1.0 - ev.y * 0.08)).clamp(2.0, 80.0);
    }
    if let Ok(mut t) = camera.single_mut() {
        let h = orbit.pitch.cos() * orbit.distance;
        t.translation = orbit.focus + Vec3::new(h * orbit.yaw.sin(), orbit.pitch.sin() * orbit.distance, h * orbit.yaw.cos());
        t.look_at(orbit.focus, Vec3::Y);
    }
}

fn keyboard_control(keys: Res<ButtonInput<KeyCode>>, mut state: ResMut<EditorState>) {
    if keys.just_pressed(KeyCode::KeyB) { state.actions.push_back(Action::Add(Primitive::Cube)); }
    if keys.just_pressed(KeyCode::KeyS) && keys.pressed(KeyCode::ControlLeft) { state.actions.push_back(Action::Save); }
    if keys.just_pressed(KeyCode::KeyO) && keys.pressed(KeyCode::ControlLeft) { state.actions.push_back(Action::Open); }
    if keys.just_pressed(KeyCode::KeyD) && keys.pressed(KeyCode::ControlLeft) { state.actions.push_back(Action::Duplicate); }
    if keys.just_pressed(KeyCode::Delete) || keys.just_pressed(KeyCode::Backspace) { state.actions.push_back(Action::Delete); }
    if keys.just_pressed(KeyCode::ArrowLeft) { state.actions.push_back(Action::MoveX(-0.1)); }
    if keys.just_pressed(KeyCode::ArrowRight) { state.actions.push_back(Action::MoveX(0.1)); }
    if keys.just_pressed(KeyCode::ArrowUp) { state.actions.push_back(Action::MoveZ(-0.1)); }
    if keys.just_pressed(KeyCode::ArrowDown) { state.actions.push_back(Action::MoveZ(0.1)); }
    if keys.just_pressed(KeyCode::PageUp) { state.actions.push_back(Action::MoveY(0.1)); }
    if keys.just_pressed(KeyCode::PageDown) { state.actions.push_back(Action::MoveY(-0.1)); }
    if keys.just_pressed(KeyCode::Equal) { state.actions.push_back(Action::Scale(1.1)); }
    if keys.just_pressed(KeyCode::Minus) { state.actions.push_back(Action::Scale(0.9)); }
}

fn select_object(
    buttons: Res<ButtonInput<MouseButton>>, windows: Query<&Window>,
    cameras: Query<(&Camera, &GlobalTransform), With<EditorCamera>>,
    objects: Query<(&GlobalTransform, &SceneObject)>, mut state: ResMut<EditorState>,
) {
    if !buttons.just_pressed(MouseButton::Left) { return; }
    let Ok(window) = windows.single() else { return };
    let Some(cursor) = window.cursor_position() else { return };
    let Ok((camera, camera_transform)) = cameras.single() else { return };
    let Ok(ray) = camera.viewport_to_world(camera_transform, cursor) else { return };
    let mut nearest: Option<(f32, Uuid, String)> = None;
    for (transform, object) in &objects {
        let center = transform.translation();
        let radius = transform.compute_transform().scale.max_element() * 0.9;
        let offset = ray.origin - center;
        let b = offset.dot(*ray.direction);
        let discriminant = b * b - (offset.length_squared() - radius * radius);
        if discriminant < 0.0 { continue; }
        let distance = -b - discriminant.sqrt();
        if distance >= 0.0 && nearest.as_ref().map_or(true, |n| distance < n.0) {
            nearest = Some((distance, object.id, object.name.clone()));
        }
    }
    if let Some((_, id, name)) = nearest {
        state.selected = Some(id);
        state.status = format!("SELECTED · {name}");
    }
}

fn execute_actions(
    mut commands: Commands, mut state: ResMut<EditorState>, mut orbit: ResMut<OrbitCamera>,
    mut meshes: ResMut<Assets<Mesh>>, mut materials: ResMut<Assets<StandardMaterial>>,
    mut objects: Query<(Entity, &mut Transform, &SceneObject)>,
) {
    while let Some(action) = state.actions.pop_front() {
        match action {
            Action::Add(kind) => {
                state.counter += 1;
                let doc = new_doc(kind, state.counter);
                spawn_object(&mut commands, &mut meshes, &mut materials, &doc);
                state.selected = Some(doc.id);
                state.status = format!("CREATED · {}", doc.name);
            }
            Action::Duplicate => {
                let copy = objects.iter().find(|(_, _, o)| Some(o.id) == state.selected).map(|(_, t, o)| {
                    let mut d = new_doc(o.primitive, state.counter + 1);
                    d.name = format!("{}_Copy", o.name);
                    d.position = t.translation.to_array();
                    d.position[0] += 0.8;
                    let (x, y, z) = t.rotation.to_euler(EulerRot::XYZ);
                    d.rotation = [x.to_degrees(), y.to_degrees(), z.to_degrees()];
                    d.scale = t.scale.to_array();
                    d
                });
                if let Some(doc) = copy {
                    state.counter += 1;
                    spawn_object(&mut commands, &mut meshes, &mut materials, &doc);
                    state.selected = Some(doc.id);
                    state.status = "DUPLICATED".into();
                }
            }
            Action::Delete => {
                let mut deleted = false;
                for (entity, _, object) in &objects {
                    if Some(object.id) == state.selected {
                        commands.entity(entity).despawn();
                        deleted = true;
                        break;
                    }
                }
                state.selected = None;
                state.status = if deleted { "DELETED" } else { "NOTHING SELECTED" }.into();
            }
            Action::MoveX(v) => move_selected(&mut objects, state.selected, |t| t.translation.x += v),
            Action::MoveY(v) => move_selected(&mut objects, state.selected, |t| t.translation.y += v),
            Action::MoveZ(v) => move_selected(&mut objects, state.selected, |t| t.translation.z += v),
            Action::Scale(v) => move_selected(&mut objects, state.selected, |t| t.scale *= v),
            Action::Focus => {
                if let Some((_, t, _)) = objects.iter().find(|(_, _, o)| Some(o.id) == state.selected) {
                    orbit.focus = t.translation;
                }
            }
            Action::Save => {
                let mut project = ProjectDoc { format: "dev3d-scene".into(), version: 1, objects: Vec::new() };
                for (_, t, o) in &objects {
                    let (x, y, z) = t.rotation.to_euler(EulerRot::XYZ);
                    project.objects.push(ObjectDoc {
                        id: o.id, name: o.name.clone(), primitive: o.primitive,
                        position: t.translation.to_array(),
                        rotation: [x.to_degrees(), y.to_degrees(), z.to_degrees()],
                        scale: t.scale.to_array(), color: [0.36, 0.55, 0.86, 1.0], visible: true,
                    });
                }
                let result = project.validate().and_then(|_| {
                    let json = serde_json::to_string_pretty(&project).map_err(|e| e.to_string())?;
                    fs::write(&state.path, json).map_err(|e| e.to_string())
                });
                state.status = result.map(|_| format!("SAVED · {}", state.path.display()))
                    .unwrap_or_else(|e| format!("SAVE ERROR · {e}"));
            }
            Action::Open => {
                let loaded = fs::read_to_string(&state.path).map_err(|e| e.to_string())
                    .and_then(|s| serde_json::from_str::<ProjectDoc>(&s).map_err(|e| e.to_string()))
                    .and_then(|p| { p.validate()?; Ok(p) });
                match loaded {
                    Ok(project) => {
                        for (entity, _, _) in &objects { commands.entity(entity).despawn(); }
                        state.selected = None;
                        for doc in project.objects {
                            spawn_object(&mut commands, &mut meshes, &mut materials, &doc);
                        }
                        state.status = format!("OPENED · {}", state.path.display());
                    }
                    Err(e) => state.status = format!("OPEN ERROR · {e}"),
                }
            }
        }
    }
}

fn move_selected(
    objects: &mut Query<(Entity, &mut Transform, &SceneObject)>,
    selected: Option<Uuid>, change: impl FnOnce(&mut Transform),
) {
    if let Some((_, mut transform, _)) = objects.iter_mut().find(|(_, _, o)| Some(o.id) == selected) {
        change(&mut transform);
    }
}

#[derive(Component)]
struct ActionButton(Action);

fn setup_ui(mut commands: Commands) {
    let panel = Color::srgba(0.035, 0.047, 0.068, 0.96);
    let panel_soft = Color::srgba(0.055, 0.071, 0.098, 0.94);
    let accent = Color::srgb(0.28, 0.52, 0.98);
    let muted = Color::srgb(0.58, 0.65, 0.77);
    let white = Color::srgb(0.91, 0.94, 0.99);

    commands.spawn((
        Node {
            position_type: PositionType::Absolute,
            left: Val::Px(0.0), right: Val::Px(0.0), top: Val::Px(0.0), bottom: Val::Px(0.0),
            flex_direction: FlexDirection::Column,
            padding: UiRect::all(Val::Px(10.0)),
            row_gap: Val::Px(8.0),
            ..default()
        },
        Pickable::IGNORE,
        children![
            (
                Node {
                    width: Val::Percent(100.0), height: Val::Px(52.0),
                    padding: UiRect::axes(Val::Px(16.0), Val::Px(8.0)),
                    align_items: AlignItems::Center, justify_content: JustifyContent::SpaceBetween,
                    flex_direction: FlexDirection::Row,
                    ..default()
                },
                BackgroundColor(panel),
                BorderRadius::all(Val::Px(12.0)),
                children![
                    (
                        Node { flex_direction: FlexDirection::Column, row_gap: Val::Px(1.0), ..default() },
                        children![
                            (Text::new("DEV3D AI"), TextFont { font_size: 18.0, ..default() }, TextColor(accent)),
                            (Text::new("3D CREATION STUDIO"), TextFont { font_size: 8.0, ..default() }, TextColor(muted))
                        ]
                    ),
                    (Text::new("SCENE  /  UNTITLED"), TextFont { font_size: 11.0, ..default() }, TextColor(white)),
                    (Text::new("LOCAL PROJECT"), TextFont { font_size: 9.0, ..default() }, TextColor(muted))
                ]
            ),
            (
                Node {
                    width: Val::Percent(100.0), flex_grow: 1.0,
                    flex_direction: FlexDirection::Row, column_gap: Val::Px(8.0),
                    ..default()
                },
                children![
                    (
                        Node {
                            width: Val::Px(190.0), min_width: Val::Px(150.0),
                            flex_direction: FlexDirection::Column, row_gap: Val::Px(7.0),
                            padding: UiRect::all(Val::Px(11.0)),
                            ..default()
                        },
                        BackgroundColor(panel),
                        BorderRadius::all(Val::Px(12.0)),
                        children![
                            (Text::new("ADD OBJECT"), TextFont { font_size: 10.0, ..default() }, TextColor(muted)),
                            ui_button("＋   Cube", Action::Add(Primitive::Cube)),
                            ui_button("＋   Sphere", Action::Add(Primitive::Sphere)),
                            ui_button("＋   Cylinder", Action::Add(Primitive::Cylinder)),
                            ui_button("＋   Plane", Action::Add(Primitive::Plane)),
                            ui_button("＋   Cone", Action::Add(Primitive::Cone)),
                            (Text::new("OBJECT TOOLS"), TextFont { font_size: 10.0, ..default() }, TextColor(muted)),
                            ui_button("Duplicate", Action::Duplicate),
                            ui_button("Delete object", Action::Delete),
                            ui_button("Focus selection", Action::Focus),
                            (Text::new("PROJECT"), TextFont { font_size: 10.0, ..default() }, TextColor(muted)),
                            ui_button("Save project", Action::Save),
                            ui_button("Open project", Action::Open)
                        ]
                    ),
                    (
                        Node {
                            flex_grow: 1.0, min_width: Val::Px(80.0),
                            justify_content: JustifyContent::End,
                            align_items: AlignItems::Start,
                            padding: UiRect::all(Val::Px(8.0)),
                            ..default()
                        },
                        children![
                            (
                                Node { padding: UiRect::axes(Val::Px(10.0), Val::Px(7.0)), ..default() },
                                BackgroundColor(Color::srgba(0.025, 0.035, 0.052, 0.72)),
                                BorderRadius::all(Val::Px(8.0)),
                                children![
                                    (Text::new("3D VIEWPORT"), TextFont { font_size: 9.0, ..default() }, TextColor(muted))
                                ]
                            )
                        ]
                    ),
                    (
                        Node {
                            width: Val::Px(205.0), min_width: Val::Px(160.0),
                            flex_direction: FlexDirection::Column, row_gap: Val::Px(8.0),
                            padding: UiRect::all(Val::Px(11.0)),
                            ..default()
                        },
                        BackgroundColor(panel),
                        BorderRadius::all(Val::Px(12.0)),
                        children![
                            (Text::new("INSPECTOR"), TextFont { font_size: 11.0, ..default() }, TextColor(accent)),
                            (Text::new("TRANSFORM"), TextFont { font_size: 9.0, ..default() }, TextColor(muted)),
                            ui_button("Move X  ←", Action::MoveX(-0.1)),
                            ui_button("Move X  →", Action::MoveX(0.1)),
                            ui_button("Move Y  +", Action::MoveY(0.1)),
                            ui_button("Move Y  −", Action::MoveY(-0.1)),
                            ui_button("Move Z  −", Action::MoveZ(-0.1)),
                            ui_button("Move Z  +", Action::MoveZ(0.1)),
                            ui_button("Scale up", Action::Scale(1.1)),
                            ui_button("Scale down", Action::Scale(0.9)),
                            (Text::new("Select an object in the viewport to edit it."), TextFont { font_size: 9.0, ..default() }, TextColor(muted))
                        ]
                    )
                ]
            ),
            (
                Node {
                    width: Val::Percent(100.0), min_height: Val::Px(34.0),
                    padding: UiRect::axes(Val::Px(12.0), Val::Px(7.0)),
                    flex_direction: FlexDirection::Row,
                    align_items: AlignItems::Center,
                    justify_content: JustifyContent::SpaceBetween,
                    ..default()
                },
                BackgroundColor(panel_soft),
                BorderRadius::all(Val::Px(9.0)),
                children![
                    (Text::new("STATUS: READY · DEV3D AI"), TextFont { font_size: 9.0, ..default() }, TextColor(accent)),
                    (Text::new("ORBIT: MIDDLE/RIGHT   PAN: SHIFT + MIDDLE   ZOOM: SCROLL"), TextFont { font_size: 8.0, ..default() }, TextColor(muted))
                ]
            )
        ]
    ));
}

fn ui_button(label: &'static str, action: Action) -> impl Bundle {
    (Button, ActionButton(action),
        Node { width: Val::Percent(100.0), min_height: Val::Px(34.0),
            padding: UiRect::axes(Val::Px(10.0), Val::Px(7.0)), align_items: AlignItems::Center, ..default() },
        BackgroundColor(Color::srgb(0.12, 0.16, 0.23)),
        BorderRadius::all(Val::Px(7.0)),
        children![(Text::new(label), TextFont { font_size: 12.0, ..default() },
            TextColor(Color::srgb(0.88, 0.91, 0.97)))])
}

fn button_control(
    mut buttons: Query<(&Interaction, &ActionButton, &mut BackgroundColor), Changed<Interaction>>,
    mut state: ResMut<EditorState>,
) {
    for (interaction, action, mut color) in &mut buttons {
        match *interaction {
            Interaction::Pressed => {
                *color = BackgroundColor(Color::srgb(0.20, 0.31, 0.49));
                state.actions.push_back(action.0);
            }
            Interaction::Hovered => *color = BackgroundColor(Color::srgb(0.16, 0.22, 0.32)),
            Interaction::None => *color = BackgroundColor(Color::srgb(0.12, 0.16, 0.23)),
        }
    }
}

fn update_status(state: Res<EditorState>, mut labels: Query<&mut Text>) {
    for mut text in &mut labels {
        if text.0.starts_with("STATUS:") { text.0 = format!("STATUS: {}", state.status); }
    }
}
