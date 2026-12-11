use base64::engine::general_purpose::STANDARD as BASE64_STANDARD;
use base64::Engine;
use std::fs;
use std::path::Path;

#[derive(Debug, Clone)]
pub struct WireGuardConfig {
    pub interface: InterfaceConfig,
    pub peer: PeerConfig,
}

#[derive(Debug, Clone)]
pub struct InterfaceConfig {
    pub private_key: [u8; 32],
    pub addresses: Vec<String>,
    pub dns: Vec<String>,
    pub mtu: Option<u16>,
}

#[derive(Debug, Clone)]
pub struct PeerConfig {
    pub public_key: [u8; 32],
    pub preshared_key: Option<[u8; 32]>,
    pub endpoint: String,
    pub allowed_ips: Vec<String>,
    pub persistent_keepalive: Option<u16>,
}

impl PeerConfig {
    /// Returns a non-sensitive short hex fingerprint of the peer public key for logging.
    pub fn public_key_fingerprint(&self) -> String {
        let encoded = hex::encode(&self.public_key[..4]);
        format!("{encoded}...")
    }
}

/// Decodes a 32-byte WireGuard key from either standard Base64 or 64-char Hex.
pub fn decode_key_32(raw: &str, field_name: &str) -> Result<[u8; 32], String> {
    let trimmed = raw.trim();
    if trimmed.is_empty() {
        return Err(format!("Missing required field: {field_name}"));
    }

    if let Ok(bytes) = BASE64_STANDARD.decode(trimmed) {
        if bytes.len() == 32 {
            let mut key = [0u8; 32];
            key.copy_from_slice(&bytes);
            return Ok(key);
        }
    }

    if let Ok(bytes) = hex::decode(trimmed) {
        if bytes.len() == 32 {
            let mut key = [0u8; 32];
            key.copy_from_slice(&bytes);
            return Ok(key);
        }
    }

    Err(format!(
        "Invalid {field_name}: expected 32-byte base64 or hex WireGuard key"
    ))
}

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
enum Section {
    None,
    Interface,
    Peer,
}

pub fn parse_wireguard_config_file(path: &Path) -> Result<WireGuardConfig, String> {
    let content = fs::read_to_string(path)
        .map_err(|e| format!("Failed to read WireGuard config '{}': {}", path.display(), e))?;
    parse_wireguard_config(&content)
}

pub fn parse_wireguard_config(content: &str) -> Result<WireGuardConfig, String> {
    let mut section = Section::None;

    let mut private_key_raw: Option<String> = None;
    let mut addresses: Vec<String> = Vec::new();
    let mut dns: Vec<String> = Vec::new();
    let mut mtu: Option<u16> = None;

    let mut public_key_raw: Option<String> = None;
    let mut preshared_key_raw: Option<String> = None;
    let mut endpoint: Option<String> = None;
    let mut allowed_ips: Vec<String> = Vec::new();
    let mut persistent_keepalive: Option<u16> = None;

    for raw_line in content.lines() {
        let line = strip_comment(raw_line).trim();
        if line.is_empty() {
            continue;
        }

        if line.starts_with('[') && line.ends_with(']') {
            let header = line[1..line.len() - 1].trim().to_ascii_lowercase();
            section = match header.as_str() {
                "interface" => Section::Interface,
                "peer" => Section::Peer,
                _ => Section::None,
            };
            continue;
        }

        let Some((k, v)) = line.split_once('=') else {
            continue;
        };
        let key = k.trim().to_ascii_lowercase();
        let val = v.trim();
        if val.is_empty() {
            continue;
        }

        match section {
            Section::Interface => match key.as_str() {
                "privatekey" => private_key_raw = Some(val.to_string()),
                "address" => addresses.extend(split_csv(val)),
                "dns" => dns.extend(split_csv(val)),
                "mtu" => {
                    let parsed = val
                        .parse::<u16>()
                        .map_err(|_| format!("Invalid Interface MTU value: '{val}'"))?;
                    mtu = Some(parsed);
                }
                _ => {}
            },
            Section::Peer => match key.as_str() {
                "publickey" => public_key_raw = Some(val.to_string()),
                "presharedkey" => preshared_key_raw = Some(val.to_string()),
                "endpoint" => endpoint = Some(val.to_string()),
                "allowedips" => allowed_ips.extend(split_csv(val)),
                "persistentkeepalive" => {
                    let parsed = val
                        .parse::<u16>()
                        .map_err(|_| format!("Invalid Peer PersistentKeepalive value: '{val}'"))?;
                    if parsed > 0 {
                        persistent_keepalive = Some(parsed);
                    }
                }
                _ => {}
            },
            Section::None => {}
        }
    }

    let private_key = decode_key_32(
        private_key_raw
            .as_deref()
            .ok_or_else(|| "Missing [Interface] PrivateKey".to_string())?,
        "PrivateKey",
    )?;

    let public_key = decode_key_32(
        public_key_raw
            .as_deref()
            .ok_or_else(|| "Missing [Peer] PublicKey".to_string())?,
        "PublicKey",
    )?;

    let preshared_key = match preshared_key_raw.as_deref() {
        Some(raw) => Some(decode_key_32(raw, "PresharedKey")?),
        None => None,
    };

    let endpoint = endpoint.ok_or_else(|| "Missing [Peer] Endpoint".to_string())?;
    if addresses.is_empty() {
        return Err("Missing [Interface] Address".to_string());
    }
    if allowed_ips.is_empty() {
        allowed_ips.push("0.0.0.0/0".to_string());
    }

    Ok(WireGuardConfig {
        interface: InterfaceConfig {
            private_key,
            addresses,
            dns,
            mtu,
        },
        peer: PeerConfig {
            public_key,
            preshared_key,
            endpoint,
            allowed_ips,
            persistent_keepalive,
        },
    })
}

fn strip_comment(line: &str) -> &str {
    let hash_idx = line.find('#');
    let semi_idx = line.find(';');
    match (hash_idx, semi_idx) {
        (Some(a), Some(b)) => &line[..a.min(b)],
        (Some(a), None) => &line[..a],
        (None, Some(b)) => &line[..b],
        (None, None) => line,
    }
}

fn split_csv(val: &str) -> Vec<String> {
    val.split(',')
        .map(str::trim)
        .filter(|s| !s.is_empty())
        .map(ToString::to_string)
        .collect()
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn parses_valid_wireguard_config() {
        let priv_b64 = BASE64_STANDARD.encode([0x11u8; 32]);
        let pub_b64 = BASE64_STANDARD.encode([0x22u8; 32]);
        let sample = format!(
            r#"
# Dummy test config (placeholder keys only)
[Interface]
PrivateKey = {priv_b64}
Address = 10.66.66.2/32, fd42:42:42::2/128
DNS = 175.45.184.1, 1.1.1.1
MTU = 1280

[Peer]
PublicKey = {pub_b64}
Endpoint = 203.0.113.10:51820
AllowedIPs = 10.0.0.0/8, 175.45.184.0/22
PersistentKeepalive = 25
"#
        );

        let cfg = parse_wireguard_config(&sample).expect("config should parse");
        assert_eq!(cfg.interface.private_key, [0x11u8; 32]);
        assert_eq!(cfg.interface.addresses, vec!["10.66.66.2/32", "fd42:42:42::2/128"]);
        assert_eq!(cfg.interface.dns, vec!["175.45.184.1", "1.1.1.1"]);
        assert_eq!(cfg.interface.mtu, Some(1280));
        assert_eq!(cfg.peer.public_key, [0x22u8; 32]);
        assert_eq!(cfg.peer.endpoint, "203.0.113.10:51820");
        assert_eq!(cfg.peer.allowed_ips, vec!["10.0.0.0/8", "175.45.184.0/22"]);
        assert_eq!(cfg.peer.persistent_keepalive, Some(25));
    }

    #[test]
    fn rejects_missing_private_key() {
        let pub_b64 = BASE64_STANDARD.encode([0x22u8; 32]);
        let sample = format!(
            "[Interface]\nAddress = 10.0.0.2/32\n[Peer]\nPublicKey = {pub_b64}\nEndpoint = 203.0.113.10:51820\n"
        );
        let err = parse_wireguard_config(&sample).unwrap_err();
        assert!(err.contains("PrivateKey"));
    }
}
