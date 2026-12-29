use std::io;
use std::net::{TcpStream, ToSocketAddrs};
use std::time::Duration;

const ALLOWED_HOSTS: &[&str] = &[
    "mconnect.gxx.garenanow.com",
    "f.gxx.garenanow.com",
    "captcha.garena.com",
];

fn is_allowed_host(host: &str) -> bool {
    let normalized = host.trim().trim_end_matches('.').to_ascii_lowercase();
    if ALLOWED_HOSTS.iter().any(|allowed| *allowed == normalized) {
        return true;
    }
    #[cfg(test)]
    if normalized == "127.0.0.1" {
        return true;
    }
    false
}

/// Resolves a host and connects to the first reachable address.
///
/// Only the three official Garena endpoints required by the avatar flow are
/// permitted, guaranteeing credentials and traffic can never be sent elsewhere.
pub fn connect_tcp(host: &str, port: u16, timeout: Duration) -> io::Result<TcpStream> {
    if !is_allowed_host(host) {
        return Err(io::Error::new(
            io::ErrorKind::PermissionDenied,
            "destination host is not allowed",
        ));
    }
    let addrs = (host, port).to_socket_addrs()?;
    let mut last_error = None;
    let mut saw_address = false;
    for addr in addrs {
        saw_address = true;
        match TcpStream::connect_timeout(&addr, timeout) {
            Ok(stream) => {
                let _ = stream.set_nodelay(true);
                return Ok(stream);
            }
            Err(err) => last_error = Some(err),
        }
    }
    Err(last_error.unwrap_or_else(|| {
        if saw_address {
            io::Error::other("connection failed")
        } else {
            io::Error::new(io::ErrorKind::AddrNotAvailable, "host did not resolve")
        }
    }))
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn allows_only_garena_hosts() {
        assert!(is_allowed_host("mconnect.gxx.garenanow.com"));
        assert!(is_allowed_host("f.gxx.garenanow.com"));
        assert!(is_allowed_host("captcha.garena.com"));
        assert!(is_allowed_host("F.GXX.GARENANOW.COM."));
        assert!(!is_allowed_host("example.com"));
        assert!(!is_allowed_host("garena.com.evil.test"));
        assert!(!is_allowed_host("evil.garenanow.com"));
        let err = connect_tcp("example.com", 80, Duration::from_secs(1)).unwrap_err();
        assert_eq!(err.kind(), io::ErrorKind::PermissionDenied);
    }
}
