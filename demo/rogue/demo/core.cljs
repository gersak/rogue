(ns rogue.demo.core
  "Main application entry point for demo app"
  (:require
   [clojure.string :as str]
   [replicant.dom :as r]
   [rogue.demo.state :as state]
   [rogue.demo.state.auth :as auth]
   [rogue.demo.state.connections :as connections]
   [rogue.demo.state.iam.users :as iam-users]
   [rogue.demo.state.navigation :as nav]
   [rogue.demo.state.routes :as routes]
   [rogue.demo.storage :as storage]
   [rogue.demo.ui.app :as ui-app]
   [rogue.demo.ui.icons :as icons]
   [rogue.demo.ui.login :as login]
   [rogue.transport :as transport]
   [ty.router :as router]))

(goog-define ROUTER_BASE "")

;; ============================================================================
;; OAuth Callback Handling
;; ============================================================================

(defn handle-oauth-callback!
  "Handle OAuth redirect callback"
  []
  (when (some (partial = js/window.location.pathname) ["/callback" "/silent-callback"])
    (js/console.log "🔄 Handling OAuth callback...")
    (js/console.log "Current URL:" js/window.location.href)

    ;; Need to recreate UserManager for callback
    (if-let [conn (storage/get-selected-connection)]
      (do
        (js/console.log "📌 Selected connection:" (:url conn))
        (auth/init! (:url conn))

        (-> (auth/handle-callback!)
            (.then (fn [user]
                     (js/console.log "✅ OAuth callback successful!")
                     (js/console.log "State updated, redirecting to home...")
                     ;; Redirect to root
                     (router/navigate! ::routes/root)))
            (.catch (fn [error]
                      (js/console.error "❌ OAuth callback error:" error)
                      (js/console.error "Error details:" (.-message error))
                      (state/write :rogue.demo.state.auth/error {:error (str "Authentication failed: " (.-message error))})))))
      (do
        (js/console.error "❌ No selected connection found!")
        (state/write :rogue.demo.state.auth/loading {:loading? false})
        (state/write :rogue.demo.state.auth/error {:error "No connection configured. Please select a backend."})))))

;; ============================================================================
;; Rendering
;; ============================================================================

(defn render-app
  "Main render function - decides which component to show"
  []
  (cond
    ;; If authenticated, show main app
    (state/read :rogue.demo.state.auth/authenticated?) (ui-app/main-app)

    ;; If loading, show loading screen
    (state/read :rogue.demo.state.auth/loading?) (login/loading-screen)

    ;; Otherwise show login page
    :else (login/login-page)))

(defn mount!
  "Mount the application to the DOM"
  []
  (r/render (.getElementById js/document "app") (render-app)))

;; ============================================================================
;; Initialization
;; ============================================================================

(defn init-auth!
  "Initialize authentication on app start"
  []
  (js/console.log "Initializing authentication...")

  ;; Load connections from localStorage into state
  (let [connections (storage/load-connections)]
    (state/write ::connections/set-all {:connections connections})

    ;; Ensure at least one connection exists
    (when (empty? connections)
      (storage/ensure-default-connection!)
      (state/write ::connections/set-all {:connections (storage/load-connections)})))

  ;; If we have a selected connection, try to restore session
  (when-let [conn (storage/get-selected-connection)]
    (js/console.log "Found selected connection, attempting to restore session...")
    (auth/init! (:url conn))
    (auth/try-restore-session!)))

(defn ^:dev/after-load init []
  "Main initialization function called by shadow-cljs"
  (js/console.log "🚀 Initializing Rogue OIDC Client...")

  ;; Setup single watch for entire app state
  (add-watch state/db ::app-watch
             (fn [_ _ _ _]
               (mount!)))

  (add-watch router/*router* ::router
             (fn [_ _ _ _]
               (mount!)))

  ;; Check if we're on callback page
  (cond
    (= js/window.location.pathname "/callback")
    (handle-oauth-callback!)
    (= js/window.location.pathname "/silent-callback")
    (handle-oauth-callback!)
    ;;
    (state/read :rogue.demo.state.auth/authenticated?)
    nil
    ;;
    :else (init-auth!))

  ;; Initialize router
  (router/init! (when-not (str/blank? ROUTER_BASE) ROUTER_BASE))

  ;; Watch router for changes and sync with navigation state
  (add-watch router/*router* ::nav-sync
             (fn [_ _ _ _]
               (when-let [current (routes/current-route)]
                 (state/write ::nav/active-route current))))

  ;; Sync initial route
  (when-let [current (routes/current-route)]
    (state/write ::nav/active-route current))
  ;;
  (mount!))
