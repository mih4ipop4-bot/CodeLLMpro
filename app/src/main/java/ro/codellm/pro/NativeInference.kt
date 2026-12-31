package ro.codellm.pro

/**
 * JNI boundary for the Rust orchestration core.
 *
 * The native library is loaded only after the Rust Android artifact has been
 * built and packaged. This status call is diagnostic only; it does not claim
 * that llama.cpp inference is available.
 */
object NativeInference {
    init {
        System.loadLibrary("codellm_core")
    }

    external fun nativeCoreStatus(): String
}
