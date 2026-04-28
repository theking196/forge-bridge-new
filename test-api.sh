#!/bin/bash
# Forge Bridge API Test Script
# Run this after starting Forge Bridge and adding an OpenAI provider

BASE_URL="http://localhost:8745/api/v1"

echo "=== Forge Bridge API Test ==="
echo ""

echo "1. Health check..."
curl -s "$BASE_URL/providers" | python3 -m json.tool 2>/dev/null || echo "Server not running or no providers"
echo ""

echo "2. Test generation (requires openai-api configured)..."
curl -N -X POST "$BASE_URL/generate" \
  -H "Content-Type: application/json" \
  -d '{
    "provider": "openai-api",
    "model": "gpt-4o-mini",
    "messages": [{"role": "user", "content": "Say hello in one word"}],
    "stream": true
  }'
echo ""

echo ""
echo "=== Test Complete ==="
