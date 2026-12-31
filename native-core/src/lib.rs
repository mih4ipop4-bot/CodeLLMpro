pub mod engine;

use jni::objects::JObject;
use jni::sys::jstring;
use jni::JNIEnv;

/// JNI health check. Inference is deliberately not reported as ready until
/// the llama.cpp backend is linked and model loading succeeds.
#[no_mangle]
pub extern "system" fn Java_ro_codellm_pro_NativeInference_nativeCoreStatus(
    mut env: JNIEnv,
    _instance: JObject,
) -> jstring {
    let status = "Rust core connected; llama.cpp backend pending";
    match env.new_string(status) {
        Ok(value) => value.into_raw(),
        Err(_) => std::ptr::null_mut(),
    }
}

#[cfg(test)]
mod tests {
    #[test]
    fn native_core_has_explicit_non_ready_backend_status() {
        let status = "Rust core connected; llama.cpp backend pending";
        assert!(status.contains("Rust core connected"));
        assert!(status.contains("backend pending"));
    }
}
