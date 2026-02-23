(ns rogue.demo.state
  "Central application state atom and multimethod interface.

   This namespace contains ONLY:
   - The global state atom
   - Read/write multimethod declarations
   - Debug helpers

   Individual features implement read/write methods in their namespaces."
  (:refer-clojure :exclude [read]))

(defonce db
  (atom {:auth {:user nil
                :token nil
                :access nil
                :loading false
                :authenticated false
                :error nil}

         :graphql {:loading false
                   :result nil
                   :error nil}

         :user-settings {:loading? false
                         :error nil
                         :current-tab "profile"
                         :user nil
                         :profile-form {:data {}
                                        :errors {}
                                        :touched #{}
                                        :saving? false
                                        :success? false}
                         :password-form {:data {:current_password ""
                                                :new_password ""
                                                :confirm_password ""}
                                         :errors {}
                                         :touched #{}
                                         :saving? false
                                         :success? false}}

         :settings {:show-modal false
                    :loading false
                    :active-tab :profile
                    :form-data {}
                    :original-data {}
                    :errors {}
                    :success nil}

         :connections []

         :ui {:show-add-connection false
              :theme "light"}

         :iam/users {:items []
                     :loading? false
                     :loading-more? false
                     :error nil
                     :offset 0
                     :limit 50
                     :has-more? true}}))

(defmulti read
  "Read from application state."
  (fn
    ([key] key)
    ([key _] key)))

(defmulti write
  "Write to application state."
  (fn [key _args] key))

(defmethod read :default [key _]
  (throw (ex-info (str "No read method for key: " key) {:key key})))

(defmethod write :default [key _]
  (throw (ex-info (str "No write method for key: " key) {:key key})))

(defn dump-state []
  (js/console.log "App State:" (clj->js @db)))

(defn get-state []
  @db)

(when ^boolean goog.DEBUG
  (set! js/window.appState db))
