// Turns an axios error into text a person can read
export function getErrorMessage(error) {
    if (error.response?.data?.error) {
        return error.response.data.error
    }
    if (error.response) {
        return `Something went wrong (error ${error.response.status})`
    }
    return 'Cannot reach the server. Check that the backend is running.'
}