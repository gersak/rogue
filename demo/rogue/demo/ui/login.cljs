(ns rogue.demo.ui.login
  "Login page with connection selector"
  (:require [rogue.demo.state :as state]
            [rogue.demo.state.auth :as auth]
            [rogue.demo.state.connections :as connections]
            [rogue.demo.state.ui :as ui]
            [rogue.demo.storage :as storage]))

;; ============================================================================
;; Event Handlers
;; ============================================================================

(defn on-connection-click
  "Handle clicking on a connection to select it"
  [id]
  (fn []
    (storage/select-connection! id)
    (swap! state/db assoc :connections (storage/load-connections))))

(defn on-login-click
  "Handle login button click"
  []
  (when-let [conn (storage/get-selected-connection)]
    (auth/init! (:url conn))
    (auth/signin!)))

(defn on-add-connection
  "Handle adding a new connection"
  [event]
  (.preventDefault event)
  (let [form (.-target event)
        name-input (.querySelector form "ty-input[name=name]")
        url-input (.querySelector form "ty-input[name=url]")
        name (.-value name-input)
        url (.-value url-input)]
    (when (and (seq name) (seq url))
      (storage/add-connection! name url)
      (state/write :rogue.demo.state.connections/set-all)  {:connections (storage/load-connections)}
      (state/write :rogue.demo.state.ui/set-add-form-visible {:visible? false})
      ;; Clear form
      (set! (.-value name-input) "")
      (set! (.-value url-input) ""))))

(defn on-remove-connection
  "Handle removing a connection"
  [id]
  (fn []
    (storage/remove-connection! id)
    (state/write :rogue.demo.state.connections/set-all)  {:connections (storage/load-connections)}))

(defn toggle-add-form
  "Toggle the add connection form"
  []
  (state/write :rogue.demo.state.ui/toggle-add-form {}))

;; ============================================================================
;; Components
;; ============================================================================

;; Removed - using connection-list instead

(defn connection-list
  "List of saved connections - click to select"
  []
  (let [connections (:connections @state/db)
        selected-id (:id (storage/get-selected-connection))]
    [:div.space-y-3.max-h-80.overflow-y-auto.pr-1
     (if (empty? connections)
       [:div.text-center.py-8
        [:p.ty-text-.text-sm.italic "No connections saved yet"]
        [:p.ty-text--.text-xs.mt-2 "Click 'New' to add your first connection"]]
       (for [conn connections]
         [:div.flex.items-center.justify-between.p-3.rounded.border.ty-border-.cursor-pointer.transition-colors
          {:key (:id conn)
           :class (if (= (:id conn) selected-id)
                    ["ty-bg-primary" "ty-border-primary"]
                    ["ty-elevated" "hover:ty-border"])
           :on {:click (on-connection-click (:id conn))}}
          [:div.flex-1
           [:div.ty-text.font-medium (:name conn)]
           [:div.ty-text-.text-xs (:url conn)]]
          [:button.ty-text-danger--.p-2.hover:ty-bg-danger.hover:ty-text-danger+.rounded.transition-colors.rounded-lg
           {:on {:click (fn [e]
                          (.stopPropagation e)
                          ((on-remove-connection (:id conn))))}
            :type "button"}
           [:ty-icon {:name "trash"
                      :size "sm"}]]]))]))

(defn add-connection-modal
  "Modal for adding a new connection"
  []
  [:ty-modal
   {:open (state/read :rogue.demo.state.ui/add-form-visible?)
    :on {:ty-modal-close toggle-add-form}}
   [:div.ty-elevated.rounded-lg.p-6.max-w-md
    [:h3.ty-text++.text-xl.font-bold.mb-4 "Add New Connection"]
    [:form.space-y-4
     {:on {:submit on-add-connection}}
     [:div
      [:ty-input
       {:type "text"
        :name "name"
        :label "Connection Name"
        :placeholder "My EYWA Server"
        :required true}]]
     [:div
      [:ty-input
       {:type "url"
        :name "url"
        :label "Server URL"
        :placeholder "https://eywa.example.com"
        :required true}]]
     [:div.flex.gap-2.justify-end
      [:ty-button
       {:type "button"
        :flavor "neutral"
        :on {:click toggle-add-form}}
       "Cancel"]
      [:ty-button
       {:type "submit"
        :flavor "primary"}
       [:ty-icon {:name "plus"
                  :size "sm"}]
       [:span.ml-2 "Add Connection"]]]]]])

(defn login-button
  "Main login button"
  []
  (let [selected (storage/get-selected-connection)
        loading? (state/read :rogue.demo.state.auth/loading?)]
    [:div.mt-6.flex.grow
     [:ty-button.flex.grow
      {:flavor "primary"
       :wide true
       :size "lg"
       :disabled (or (nil? selected) loading?)
       :on {:click on-login-click}}
      [:ty-icon {:name "login"
                 :slot "start"
                 :size "sm"}]
      [:span.ml-2
       (cond
         loading? "Redirecting..."
         selected (str "Login to " (:name selected))
         :else "Select a backend")]]]))

(defn error-message
  "Display error message if present"
  []
  (when-let [error (state/read :rogue.demo.state.auth/error)]
    [:div.ty-bg-danger-.ty-border-danger.border.rounded-lg.p-4.mb-4.flex.items-start.gap-3
     [:ty-icon.ty-text-danger++.mt-0.5
      {:name "alert-circle"
       :size "sm"}]
     [:div.flex-1
      [:h4.ty-text-danger++.font-semibold "Authentication Error"]
      [:p.ty-text-danger.text-sm.mt-1 error]]]))

(defn login-page
  "Main login page component"
  []
  [:div.ty-canvas.w-full.h-full.flex.items-center.justify-center.p-4
   [:div.ty-content.rounded-lg.shadow-lg.max-w-md.w-full.p-8
    [:div.text-center.mb-8
     [:h1.ty-text++.text-3xl.font-bold.mb-2 "EYWA Login"]
     [:p.ty-text-.text-sm "Connect to your EYWA backend"]]

    (error-message)

    ;; Main connections section
    [:div.mb-6
     [:div.flex.justify-between.items-center.mb-4
      [:h3.ty-text+.font-semibold "Saved Connections"]
      [:ty-button
       {:flavor "neutral"
        :size "sm"
        :on {:click toggle-add-form}}
       [:ty-icon {:name "plus"
                  :slot "start"
                  :size "sm"}]
       [:span "New"]]]
     (connection-list)]

    (login-button)
    (add-connection-modal)]])

;; ============================================================================
;; Loading Screen
;; ============================================================================

(defn loading-screen
  "Loading screen shown during authentication"
  []
  [:div.ty-canvas.w-full.h-full.flex.items-center.justify-center
   [:div.text-center
    [:div.animate-spin.mb-4.flex.justify-center
     [:ty-icon.ty-text-primary
      {:name "loader"
       :size "lg"}]]
    [:p.ty-text+.text-lg "Authenticating..."]
    [:p.ty-text-.text-sm.mt-2 "Please wait while we sign you in"]]])
