(ns gersak.rogue
  "Entry point for the Rogue library.
   Public API for EYWA authentication."
  (:require
   [gersak.rogue.auth.oidc :as oidc]
   [gersak.rogue.auth.jwt :as jwt]))

;; Re-export public API
(def init! oidc/init!)
(def sign-in-redirect! oidc/signin-redirect!)
(def sign-in-silent! oidc/signin-silent!)
(def sign-out-redirect! oidc/signout-redirect!)
(def get-user oidc/get-user)
(def handle-callback! oidc/handle-callback!)

;; JWT utilities
(def decode-token jwt/decode-token)
(def extract-access jwt/extract-access)
(def process-user-token jwt/process-user-token)
