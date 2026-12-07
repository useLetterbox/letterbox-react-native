require 'json'

package = JSON.parse(File.read(File.join(__dir__, '..', 'package.json')))

Pod::Spec.new do |s|
  s.name           = 'LetterboxReactNative'
  s.version        = package['version']
  s.summary        = package['description']
  s.description    = package['description']
  s.license        = { :type => 'Commercial', :file => '../LICENSE' }
  s.author         = package['author']
  s.homepage       = package['homepage']
  s.platforms      = { :ios => '16.0' }
  s.swift_version  = '5.9'
  s.source         = { git: 'https://github.com/useLetterbox/letterbox-react-native.git', tag: s.version.to_s }
  s.static_framework = true

  s.dependency 'ExpoModulesCore'

  s.pod_target_xcconfig = { 'DEFINES_MODULE' => 'YES' }
  # The module, and the iOS SDK copied in beside it (`npm run sync`).
  s.source_files = '*.swift', 'Letterbox/**/*.swift'
  s.resource_bundles = { 'LetterboxPrivacy' => ['Letterbox/PrivacyInfo.xcprivacy'] }
end
