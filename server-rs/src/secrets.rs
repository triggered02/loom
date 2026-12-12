use aes_gcm::aead::{Aead, KeyInit};
use aes_gcm::{Aes256Gcm, Nonce};
use base64::Engine;
use base64::engine::general_purpose::URL_SAFE_NO_PAD;
use rand::RngCore;

fn cipher() -> Aes256Gcm {
    let key = &crate::config::config().secret_key;
    let mut k = [0u8; 32];
    let n = key.len().min(32);
    k[..n].copy_from_slice(&key[..n]);
    Aes256Gcm::new_from_slice(&k).expect("valid key length")
}

pub fn encrypt_secret(plain: &str) -> String {
    if plain.is_empty() {
        return String::new();
    }
    let mut iv = [0u8; 12];
    rand::thread_rng().fill_bytes(&mut iv);
    let nonce = Nonce::from_slice(&iv);
    match cipher().encrypt(nonce, plain.as_bytes()) {
        Ok(ciphertext) => {
            let tag_start = ciphertext.len().saturating_sub(16);
            let (data, tag) = ciphertext.split_at(tag_start);
            format!(
                "v1.{}.{}.{}",
                URL_SAFE_NO_PAD.encode(iv),
                URL_SAFE_NO_PAD.encode(tag),
                URL_SAFE_NO_PAD.encode(data)
            )
        }
        Err(_) => String::new(),
    }
}

pub fn decrypt_secret(encoded: &str) -> String {
    if encoded.is_empty() {
        return String::new();
    }
    let parts: Vec<&str> = encoded.split('.').collect();
    if parts.len() != 4 || parts[0] != "v1" {
        return String::new();
    }
    let Ok(iv) = URL_SAFE_NO_PAD.decode(parts[1]) else {
        return String::new();
    };
    let Ok(tag) = URL_SAFE_NO_PAD.decode(parts[2]) else {
        return String::new();
    };
    let Ok(data) = URL_SAFE_NO_PAD.decode(parts[3]) else {
        return String::new();
    };
    if iv.len() != 12 || tag.len() != 16 {
        return String::new();
    }
    let mut ciphertext = data;
    ciphertext.extend_from_slice(&tag);
    let nonce = Nonce::from_slice(&iv);
    match cipher().decrypt(nonce, ciphertext.as_ref()) {
        Ok(plain) => String::from_utf8(plain).unwrap_or_default(),
        Err(_) => String::new(),
    }
}

pub fn mask_key(key: &str) -> String {
    if key.is_empty() {
        return String::new();
    }
    let chars: Vec<char> = key.chars().collect();
    if chars.len() <= 8 {
        return "••••••••".into();
    }
    format!(
        "{}…{}",
        chars[..3].iter().collect::<String>(),
        chars[chars.len() - 4..].iter().collect::<String>()
    )
}
