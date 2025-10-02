(ns gersak.rogue.auth.jwt
  "JWT token decoding and access extraction"
  (:require
    ["jwt-decode" :refer [jwtDecode]]
    [cljs-bean.core :refer [->clj]]))

;; ============================================================================
;; Token Decoding
;; ============================================================================

(defn decode-token
  "Decode a JWT token. Returns decoded map or nil on error."
  [token]
  (try
    (->clj (jwtDecode token) :keywordize-keys true)
    (catch :default e
      (js/console.error "Failed to decode JWT:" e)
      nil)))

(defn extract-access
  "Extract access control data from decoded JWT.
   Returns map with :roles, :permissions, :super"
  [decoded]
  (when decoded
    {:permissions (set (:permissions decoded []))
     :roles (set (map #(uuid %) (:roles decoded [])))
     :groups (set (map #(uuid %) (:groups decoded [])))
     :super (boolean (:super decoded false))}))

(defn extract-user-profile
  "Extract user profile from OIDC user object"
  [user]
  (when user
    (->clj (.-profile user) :keywordize-keys true)))

(defn process-user-token
  "Process OIDC user object, extract token and access data.
   Returns map with :token, :profile, :access"
  [user]
  (when user
    (let [token (.-access_token user)
          profile (extract-user-profile user)
          decoded (decode-token token)
          access (extract-access decoded)]
      {:token token
       :profile profile
       :access access})))

;; ============================================================================
;; Token Validation
;; ============================================================================

(defn token-expired?
  "Check if a token is expired based on exp claim"
  [token]
  (when-let [decoded (decode-token token)]
    (when-let [exp (:exp decoded)]
      (let [now (/ (.now js/Date) 1000)]
        (> now exp)))))

(defn token-expires-soon?
  "Check if token expires within the next N seconds (default 60)"
  ([token] (token-expires-soon? token 60))
  ([token seconds]
   (when-let [decoded (decode-token token)]
     (when-let [exp (:exp decoded)]
       (let [now (/ (.now js/Date) 1000)
             threshold (+ now seconds)]
         (> threshold exp))))))
