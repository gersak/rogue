(ns gersak.rogue.core
  "Main application entry point"
  (:require [gersak.rogue.auth.jwt :as jwt]
            [gersak.rogue.auth.oidc :as oidc]
            [gersak.rogue.auth.storage :as storage]
            [gersak.rogue.state :as state]
            [gersak.rogue.ui.app :as app]
            [gersak.rogue.ui.icons :as icons]
            [gersak.rogue.ui.login :as login]
            [gersak.rogue.utils.replicant :as r-utils]
            [replicant.dom :as r]))

;; ============================================================================
;; Global State
;; ============================================================================

(defonce root-element (atom nil))

;; ============================================================================
;; OAuth Callback Handling
;; ============================================================================

(defn handle-oauth-callback! []
  "Handle OAuth redirect callback"
  (when (= js/window.location.pathname "/callback")
    (js/console.log "Handling OAuth callback...")
    (state/set-loading! true)

    ;; Need to recreate UserManager for callback
    (when-let [conn (storage/get-selected-connection)]
      (oidc/create-user-manager! (:url conn))

      (-> (oidc/handle-callback!)
          (.then (fn [user]
                   (js/console.log "OAuth callback successful, processing user...")
                   (let [{:keys [token profile access]} (jwt/process-user-token user)]
                     (state/set-authenticated! profile token access)
                     (js/console.log "User authenticated, redirecting to home...")
                     ;; Redirect to root
                     (set! js/window.location.href "/"))))
          (.catch (fn [error]
                    (js/console.error "OAuth callback error:" error)
                    (state/set-error! (str "Authentication failed: " (.-message error)))))))))

;; ============================================================================
;; Rendering
;; ============================================================================

(defn render-app []
  "Main render function - decides which component to show"
  (let [{:keys [authenticated loading error]} @state/auth-state
        on-callback-page? (= js/window.location.pathname "/callback")]
    (r-utils/cond-render
      ;; If on callback page, show loading (callback handler will redirect)
      on-callback-page? [login/loading-screen]

      ;; If loading, show loading screen
      loading [login/loading-screen]

      ;; If authenticated, show main app
      authenticated [app/main-app]

      ;; Otherwise show login page
      :else [login/login-page])))

(defn mount! []
  "Mount the application to the DOM"
  (when-let [el @root-element]
    (r/render el (render-app))))

(defn setup-watches! []
  "Setup atom watches to trigger re-renders"
  ;; Watch auth state changes
  (r-utils/watch-and-render! state/auth-state ::auth-watch mount!)

  ;; Watch connections changes
  (r-utils/watch-and-render! state/connections ::connections-watch mount!)

  ;; Watch UI state changes
  (r-utils/watch-and-render! state/ui-state ::ui-watch mount!))

;; ============================================================================
;; Initialization
;; ============================================================================

(defn init-auth! []
  "Initialize authentication on app start"
  (js/console.log "Initializing authentication...")

  ;; Load connections from localStorage
  (let [connections (storage/load-connections)]
    (reset! state/connections connections)

    ;; Ensure at least one connection exists
    (when (empty? connections)
      (storage/ensure-default-connection!)
      (reset! state/connections (storage/load-connections))))

  ;; If we have a selected connection, try to restore session
  (when-let [conn (storage/get-selected-connection)]
    (js/console.log "Found selected connection, attempting silent auth...")
    (oidc/init! (:url conn))))

(defn init []
  "Main initialization function called by shadow-cljs"
  (js/console.log "🚀 Initializing Rogue OIDC Client...")

  ;; Get root element
  (let [el (.getElementById js/document "app")]
    (if el
      (do
        (reset! root-element el)

        ;; Register icons
        (icons/register-icons!)

        ;; Setup state watches
        (setup-watches!)

        ;; Check if we're on callback page
        (if (= js/window.location.pathname "/callback")
          (handle-oauth-callback!)
          (init-auth!))

        ;; Initial render
        (mount!)

        (js/console.log "✅ Application initialized successfully"))
      (js/console.error "❌ Could not find #app element in DOM"))))

;; ============================================================================
;; Hot Reload Support
;; ============================================================================

(defn ^:dev/after-load reload []
  "Called by shadow-cljs on hot reload"
  (js/console.log "♻️  Hot reloading...")
  (mount!))
