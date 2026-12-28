fn main() {
    println!("cargo:rerun-if-changed=ui");
    println!("cargo:rerun-if-changed=android/AndroidManifest.xml");
    println!("cargo:rerun-if-changed=android/res");

    if std::env::var("CARGO_CFG_TARGET_OS").as_deref() == Ok("android") {
        let config = slint_build::CompilerConfiguration::new().embed_resources(
            slint_build::EmbedResourcesKind::EmbedFiles,
        );
        slint_build::compile_with_config("ui/app.slint", config).expect("Slint UI build failed");
    }
}
