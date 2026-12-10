mod editor;

use bevy::prelude::*;
use editor::{EditorPlugin, EditorState};

#[bevy_main]
pub fn main() {
    App::new()
        .insert_resource(ClearColor(Color::srgb(0.045, 0.055, 0.075)))
        .init_resource::<EditorState>()
        .add_plugins(DefaultPlugins.set(WindowPlugin {
            primary_window: Some(Window {
                title: "Dev3D AI — 3D Studio".into(),
                resolution: (1280, 800).into(),
                ..default()
            }),
            ..default()
        }))
        .add_plugins(EditorPlugin)
        .run();
}
