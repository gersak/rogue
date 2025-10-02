(ns gersak.rogue.core
  "Main application entry point"
  (:require
    [clojure.string :as str]
    [gersak.rogue.auth.jwt :as jwt]
    [gersak.rogue.auth.oidc :as oidc]
    [gersak.rogue.auth.storage :as storage]
    [gersak.rogue.state :as state]
    [gersak.rogue.ui.app :as app]
    [gersak.rogue.ui.icons :as icons]
    [gersak.rogue.ui.login :as login]
    [gersak.rogue.utils.replicant :as r-utils]
    [replicant.dom :as r]
    [ty.router :as router]))


(goog-define ROUTER_BASE "")

;; ============================================================================
;; OAuth Callback Handling
;; ============================================================================

(defn handle-oauth-callback!
  []
  "Handle OAuth redirect callback"
  (when (some (partial = js/window.location.pathname) ["/callback" "/silent-callback"])
    (js/console.log "🔄 Handling OAuth callback...")
    (js/console.log "Current URL:" js/window.location.href)
    (state/set-loading! true)

    ;; Need to recreate UserManager for callback
    (if-let [conn (storage/get-selected-connection)]
      (do
        (js/console.log "📌 Selected connection:" (:url conn))
        (oidc/create-user-manager! (:url conn))
        (oidc/setup-events!)

        (-> (oidc/handle-callback!)
            (.then (fn [user]
                     (js/console.log "✅ OAuth callback successful!")
                     (js/console.log "User object:" user)
                     (let [{:keys [token profile access]} (jwt/process-user-token user)]
                       (js/console.log "Token extracted, profile:" profile)
                       (state/set-authenticated! profile token access)
                       (js/console.log "State updated, redirecting to home...")
                       ;; Redirect to root
                       (router/navigate! ::router/root))))
            (.catch (fn [error]
                      (js/console.error "❌ OAuth callback error:" error)
                      (js/console.error "Error details:" (.-message error))
                      (state/set-loading! false)
                      (state/set-error! (str "Authentication failed: " (.-message error)))))))
      (do
        (js/console.error "❌ No selected connection found!")
        (state/set-loading! false)
        (state/set-error! "No connection configured. Please select a backend.")))))

;; ============================================================================
;; Rendering
;; ============================================================================

(defn render-app
  "Main render function - decides which component to show"
  []
  (cond
      ;; If authenticated, show main app
    (state/authenticated?) (app/main-app)


      ;; If loading, show loading screen
    (state/loading?) (login/loading-screen)

      ;; Otherwise show login page
    :else (login/login-page)))

(defn mount!
  "Mount the application to the DOM"
  []
  (r/render (.getElementById js/document "app") (render-app)))

;; ============================================================================
;; Initialization
;; ============================================================================

(defn init-auth! []
  "Initialize authentication on app start"
  (js/console.log "Initializing authentication...")

  ;; Load connections from localStorage into state
  (let [connections (storage/load-connections)]
    (state/set-connections! connections)

    ;; Ensure at least one connection exists
    (when (empty? connections)
      (storage/ensure-default-connection!)
      (state/set-connections! (storage/load-connections))))

  ;; If we have a selected connection, try to restore session
  (when-let [conn (storage/get-selected-connection)]
    (js/console.log "Found selected connection, attempting silent auth...")
    (oidc/init! (:url conn))))


(defn ^:dev/after-load init []
  "Main initialization function called by shadow-cljs"
  (js/console.log "🚀 Initializing Rogue OIDC Client...")
  (icons/register-icons!)


  ;; Setup single watch for entire app state
  (add-watch state/app ::app-watch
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
    (state/authenticated?)
    nil
    ;;
    :else (init-auth!))

  (router/init! (when-not (str/blank? ROUTER_BASE) ROUTER_BASE))
  ;;
  (mount!))
