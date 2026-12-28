//! Platform-independent launcher engine.
//!
//! This module contains the real launch state machine. It knows nothing about
//! Android or Slint: the Android backend implements [`MinecraftPlatform`], and
//! the UI layer consumes [`LaunchEvent`]s emitted by [`LaunchEngine`].

use std::sync::Arc;
use std::sync::atomic::{AtomicBool, Ordering};

/// Package name of Minecraft Bedrock Edition on Android.
pub const MINECRAFT_PACKAGE: &str = "com.mojang.minecraftpe";

/// An installed Minecraft package with optional human-readable version.
#[derive(Debug, Clone, PartialEq, Eq)]
pub struct Installation {
    pub version: Option<String>,
}

/// Result of checking whether Minecraft is available to launch.
#[derive(Debug, Clone, PartialEq, Eq)]
pub enum Availability {
    Ready { version: Option<String> },
    NotInstalled,
    Unknown,
}

/// Errors reported by a platform integration.
#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum PlatformError {
    /// The package has no launchable activity / launch intent.
    NoLaunchIntent,
    /// Android refused access (for example `SecurityException`).
    PermissionDenied,
    /// The package manager could not be queried.
    PackageManager,
    /// Android rejected or failed the launch request.
    Launch,
    /// The JNI / Android runtime environment itself failed.
    Environment,
}

impl PlatformError {
    /// Maps a platform error to the failure kind shown to the user.
    /// `NoLaunchIntent` is a distinct outcome and has no failure kind.
    pub fn failure_kind(self) -> Option<FailureKind> {
        match self {
            Self::NoLaunchIntent => None,
            Self::PermissionDenied => Some(FailureKind::PermissionDenied),
            Self::PackageManager => Some(FailureKind::PackageManager),
            Self::Launch => Some(FailureKind::Launch),
            Self::Environment => Some(FailureKind::Environment),
        }
    }
}

/// Coarse error categories displayed by the launching screen.
#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum FailureKind {
    PermissionDenied,
    PackageManager,
    Launch,
    Environment,
}

/// Real stages of a launch attempt.
#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum LaunchStage {
    CheckingInstallation,
    RequestingLaunch,
}

/// Final result of a launch attempt.
#[derive(Debug, Clone, PartialEq, Eq)]
pub enum LaunchOutcome {
    /// Android accepted the `startActivity` call for Minecraft.
    /// This is not confirmation that the game finished starting.
    LaunchRequested,
    NotInstalled,
    NoLaunchIntent,
    Failed(FailureKind),
    Cancelled,
}

/// Events emitted by the engine for a single attempt.
#[derive(Debug, Clone, PartialEq, Eq)]
pub enum LaunchEvent {
    Stage {
        attempt_id: u64,
        stage: LaunchStage,
    },
    Finished {
        attempt_id: u64,
        outcome: LaunchOutcome,
    },
}

/// Shared cooperative cancellation flag for an in-flight attempt.
#[derive(Debug, Clone, Default)]
pub struct CancelToken {
    cancelled: Arc<AtomicBool>,
}

impl CancelToken {
    pub fn new() -> Self {
        Self::default()
    }

    pub fn cancel(&self) {
        self.cancelled.store(true, Ordering::SeqCst);
    }

    pub fn is_cancelled(&self) -> bool {
        self.cancelled.load(Ordering::SeqCst)
    }
}

/// Android integration boundary used by the launcher engine.
pub trait MinecraftPlatform: Send + Sync {
    /// Returns `Ok(None)` when Minecraft is not installed.
    fn installation(&self) -> Result<Option<Installation>, PlatformError>;

    /// Asks Android to start Minecraft's launch intent.
    fn request_launch(&self) -> Result<(), PlatformError>;
}

/// The launcher state machine.
pub struct LaunchEngine<P> {
    platform: P,
}

impl<P: MinecraftPlatform> LaunchEngine<P> {
    pub fn new(platform: P) -> Self {
        Self { platform }
    }

    /// Checks whether Minecraft is currently installed.
    pub fn check_availability(&self) -> Availability {
        match self.platform.installation() {
            Ok(Some(Installation { version })) => Availability::Ready { version },
            Ok(None) => Availability::NotInstalled,
            Err(_) => Availability::Unknown,
        }
    }

    /// Runs one real launch attempt: checks installation, then asks Android to
    /// start Minecraft. Emits exactly one `Finished` event unless the platform
    /// implementation itself panics.
    pub fn run_attempt(
        &self,
        attempt_id: u64,
        cancel: &CancelToken,
        emit: &mut dyn FnMut(LaunchEvent),
    ) {
        if cancel.is_cancelled() {
            emit(LaunchEvent::Finished {
                attempt_id,
                outcome: LaunchOutcome::Cancelled,
            });
            return;
        }

        emit(LaunchEvent::Stage {
            attempt_id,
            stage: LaunchStage::CheckingInstallation,
        });
        if cancel.is_cancelled() {
            emit(LaunchEvent::Finished {
                attempt_id,
                outcome: LaunchOutcome::Cancelled,
            });
            return;
        }

        match self.platform.installation() {
            Ok(Some(_)) => {}
            Ok(None) => {
                emit(LaunchEvent::Finished {
                    attempt_id,
                    outcome: LaunchOutcome::NotInstalled,
                });
                return;
            }
            Err(error) => {
                emit(LaunchEvent::Finished {
                    attempt_id,
                    outcome: LaunchOutcome::Failed(
                        error.failure_kind().unwrap_or(FailureKind::PackageManager),
                    ),
                });
                return;
            }
        }

        if cancel.is_cancelled() {
            emit(LaunchEvent::Finished {
                attempt_id,
                outcome: LaunchOutcome::Cancelled,
            });
            return;
        }

        emit(LaunchEvent::Stage {
            attempt_id,
            stage: LaunchStage::RequestingLaunch,
        });
        if cancel.is_cancelled() {
            emit(LaunchEvent::Finished {
                attempt_id,
                outcome: LaunchOutcome::Cancelled,
            });
            return;
        }

        let outcome = match self.platform.request_launch() {
            Ok(()) => LaunchOutcome::LaunchRequested,
            Err(PlatformError::NoLaunchIntent) => LaunchOutcome::NoLaunchIntent,
            Err(error) => {
                LaunchOutcome::Failed(error.failure_kind().unwrap_or(FailureKind::Launch))
            }
        };
        emit(LaunchEvent::Finished {
            attempt_id,
            outcome,
        });
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use std::sync::Mutex;

    #[derive(Default)]
    struct PlatformState {
        installation: Option<Result<Option<Installation>, PlatformError>>,
        launch: Option<Result<(), PlatformError>>,
        calls: Vec<&'static str>,
        cancel_on_install: Option<CancelToken>,
    }

    #[derive(Clone)]
    struct FakePlatform {
        state: Arc<Mutex<PlatformState>>,
    }

    impl FakePlatform {
        fn new(state: PlatformState) -> Self {
            Self {
                state: Arc::new(Mutex::new(state)),
            }
        }

        fn calls(&self) -> Vec<&'static str> {
            self.state.lock().unwrap().calls.clone()
        }
    }

    impl MinecraftPlatform for FakePlatform {
        fn installation(&self) -> Result<Option<Installation>, PlatformError> {
            let mut state = self.state.lock().unwrap();
            state.calls.push("installation");
            if let Some(token) = state.cancel_on_install.take() {
                token.cancel();
            }
            state
                .installation
                .take()
                .expect("installation should be called at most once")
        }

        fn request_launch(&self) -> Result<(), PlatformError> {
            let mut state = self.state.lock().unwrap();
            state.calls.push("request_launch");
            state
                .launch
                .take()
                .expect("request_launch should be called at most once")
        }
    }

    fn installed(version: &str) -> Result<Option<Installation>, PlatformError> {
        Ok(Some(Installation {
            version: Some(version.into()),
        }))
    }

    fn run_attempt(
        platform: &FakePlatform,
        attempt_id: u64,
        cancel: &CancelToken,
    ) -> Vec<LaunchEvent> {
        let engine = LaunchEngine::new(platform.clone());
        let mut events = Vec::new();
        engine.run_attempt(attempt_id, cancel, &mut |event| events.push(event));
        events
    }

    #[test]
    fn availability_reports_version() {
        let platform = FakePlatform::new(PlatformState {
            installation: Some(installed("1.21.0")),
            ..Default::default()
        });
        let engine = LaunchEngine::new(platform);
        assert_eq!(
            engine.check_availability(),
            Availability::Ready {
                version: Some("1.21.0".into())
            }
        );
    }

    #[test]
    fn availability_reports_not_installed_without_version() {
        let platform = FakePlatform::new(PlatformState {
            installation: Some(Ok(None)),
            ..Default::default()
        });
        let engine = LaunchEngine::new(platform);
        assert_eq!(engine.check_availability(), Availability::NotInstalled);
    }

    #[test]
    fn availability_reports_unknown_on_error() {
        let platform = FakePlatform::new(PlatformState {
            installation: Some(Err(PlatformError::PackageManager)),
            ..Default::default()
        });
        let engine = LaunchEngine::new(platform);
        assert_eq!(engine.check_availability(), Availability::Unknown);
    }

    #[test]
    fn successful_attempt_emits_both_stages_then_requested() {
        let platform = FakePlatform::new(PlatformState {
            installation: Some(installed("1.21.0")),
            launch: Some(Ok(())),
            ..Default::default()
        });
        let events = run_attempt(&platform, 4, &CancelToken::new());
        assert_eq!(platform.calls(), vec!["installation", "request_launch"]);
        assert_eq!(
            events,
            vec![
                LaunchEvent::Stage {
                    attempt_id: 4,
                    stage: LaunchStage::CheckingInstallation,
                },
                LaunchEvent::Stage {
                    attempt_id: 4,
                    stage: LaunchStage::RequestingLaunch,
                },
                LaunchEvent::Finished {
                    attempt_id: 4,
                    outcome: LaunchOutcome::LaunchRequested,
                },
            ]
        );
    }

    #[test]
    fn missing_install_returns_not_installed_without_requesting_launch() {
        let platform = FakePlatform::new(PlatformState {
            installation: Some(Ok(None)),
            launch: Some(Ok(())),
            ..Default::default()
        });
        let events = run_attempt(&platform, 7, &CancelToken::new());
        assert_eq!(platform.calls(), vec!["installation"]);
        assert_eq!(
            events,
            vec![
                LaunchEvent::Stage {
                    attempt_id: 7,
                    stage: LaunchStage::CheckingInstallation,
                },
                LaunchEvent::Finished {
                    attempt_id: 7,
                    outcome: LaunchOutcome::NotInstalled,
                },
            ]
        );
    }

    #[test]
    fn installation_error_returns_failed_kind() {
        let platform = FakePlatform::new(PlatformState {
            installation: Some(Err(PlatformError::PermissionDenied)),
            launch: Some(Ok(())),
            ..Default::default()
        });
        let events = run_attempt(&platform, 1, &CancelToken::new());
        assert_eq!(platform.calls(), vec!["installation"]);
        assert_eq!(
            events.last(),
            Some(&LaunchEvent::Finished {
                attempt_id: 1,
                outcome: LaunchOutcome::Failed(FailureKind::PermissionDenied),
            })
        );
    }

    #[test]
    fn no_launch_intent_is_a_distinct_outcome() {
        let platform = FakePlatform::new(PlatformState {
            installation: Some(installed("1.21.0")),
            launch: Some(Err(PlatformError::NoLaunchIntent)),
            ..Default::default()
        });
        let events = run_attempt(&platform, 2, &CancelToken::new());
        assert_eq!(
            events.last(),
            Some(&LaunchEvent::Finished {
                attempt_id: 2,
                outcome: LaunchOutcome::NoLaunchIntent,
            })
        );
    }

    #[test]
    fn launch_failure_is_reported_as_failed_with_kind() {
        let platform = FakePlatform::new(PlatformState {
            installation: Some(installed("1.21.0")),
            launch: Some(Err(PlatformError::Launch)),
            ..Default::default()
        });
        let events = run_attempt(&platform, 3, &CancelToken::new());
        assert_eq!(platform.calls(), vec!["installation", "request_launch"]);
        assert_eq!(
            events.last(),
            Some(&LaunchEvent::Finished {
                attempt_id: 3,
                outcome: LaunchOutcome::Failed(FailureKind::Launch),
            })
        );
    }

    #[test]
    fn cancellation_before_start_does_not_touch_platform() {
        let platform = FakePlatform::new(PlatformState {
            installation: Some(installed("1.21.0")),
            launch: Some(Ok(())),
            ..Default::default()
        });
        let cancel = CancelToken::new();
        cancel.cancel();
        let events = run_attempt(&platform, 5, &cancel);
        assert!(platform.calls().is_empty());
        assert_eq!(
            events,
            vec![LaunchEvent::Finished {
                attempt_id: 5,
                outcome: LaunchOutcome::Cancelled,
            }]
        );
    }

    #[test]
    fn cancellation_during_installation_stops_before_launch_request() {
        let cancel = CancelToken::new();
        let platform = FakePlatform::new(PlatformState {
            installation: Some(installed("1.21.0")),
            launch: Some(Ok(())),
            cancel_on_install: Some(cancel.clone()),
            ..Default::default()
        });
        let events = run_attempt(&platform, 6, &cancel);
        assert_eq!(platform.calls(), vec!["installation"]);
        assert_eq!(
            events.last(),
            Some(&LaunchEvent::Finished {
                attempt_id: 6,
                outcome: LaunchOutcome::Cancelled,
            })
        );
    }
}
